#include <jni.h>
#include <android/asset_manager_jni.h>
#include <string>
#include <memory>
#include <whisper.h>

extern "C" JNIEXPORT jbyteArray JNICALL
Java_ar_noche_notas_Voice_recognize(JNIEnv* env, jclass, jobject assets, jfloatArray data, jint count, jstring local) {
    if (count <= 0 || count > env->GetArrayLength(data)) return nullptr;
    auto opt = whisper_context_default_params();
    opt.use_gpu = false;
    std::unique_ptr<whisper_context, decltype(&whisper_free)> ctx(nullptr,whisper_free);
    if (local) {
        const char *path = env->GetStringUTFChars(local, nullptr);
        if (!path) return nullptr;
        ctx.reset(whisper_init_from_file_with_params(path,opt));
        env->ReleaseStringUTFChars(local,path);
    } else {
        std::unique_ptr<AAsset, decltype(&AAsset_close)> model(
            AAssetManager_open(AAssetManager_fromJava(env, assets), "tiny.bin", AASSET_MODE_BUFFER), AAsset_close);
        if (!model) return nullptr;
        auto bytes = AAsset_getBuffer(model.get());
        if (!bytes) return nullptr;
        ctx.reset(whisper_init_from_buffer_with_params(const_cast<void*>(bytes), AAsset_getLength(model.get()), opt));
    }
    if (!ctx) return nullptr;
    auto p = whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
    p.n_threads = local ? 4 : 2;
    // Short memos need less padding than Whisper's default 30-second window.
    // Keep at least 10 seconds, with two seconds of trailing context.
    if (local && count <= 26 * 16000) {
        const int blocks = (count + 31999) / 32000 + 1;
        p.audio_ctx = (blocks < 5 ? 5 : blocks) * 100;
    }
    p.language = "es";
    p.no_context = true;
    p.print_progress = p.print_realtime = p.print_timestamps = p.print_special = false;
    p.temperature_inc = 0;
    jfloat *samples = env->GetFloatArrayElements(data, nullptr);
    if (!samples) return nullptr;
    int result = whisper_full(ctx.get(), p, samples, count);
    env->ReleaseFloatArrayElements(data, samples, JNI_ABORT);
    if (result) return nullptr;
    std::string text;
    for (int i=0; i<whisper_full_n_segments(ctx.get()); ++i)
        text += whisper_full_get_segment_text(ctx.get(),i);
    auto output = env->NewByteArray(text.size());
    if (output) env->SetByteArrayRegion(output,0,text.size(),reinterpret_cast<const jbyte*>(text.data()));
    return output;
}
