"""Store a signed release in Git without duplicating ~606 MB of immutable models."""
import gzip, hashlib, os, shutil, struct, sys, zipfile
from pathlib import Path
from urllib.request import urlopen

models = {
    'assets/tiny.bin': ('ggml-tiny-q5_1.bin','818710568da3ca15689e31a743197b520007872ff9576237bda97bd1b469c3d7'),
    'assets/precise.bin': ('ggml-large-v3-turbo-q5_0.bin','394221709cd5ad1f40c46e6031ca61bce88931e6e088c188294c6d5a55ffa7e2'),
}

def digest(path):
    with open(path, 'rb') as stream:
        h = hashlib.sha256()
        for part in iter(lambda: stream.read(1048576), b''):
            h.update(part)
        return h.hexdigest()

def regions(apk):
    with zipfile.ZipFile(apk) as z, open(apk,'rb') as src:
        for name in models:
            item=z.getinfo(name)
            assert item.compress_type==zipfile.ZIP_STORED
            src.seek(item.header_offset+26)
            n,extra=struct.unpack('<HH',src.read(4))
            yield item.header_offset+30+n+extra,item.file_size,name

def fetch():
    for name,(model,sha) in models.items():
        dest=Path(name)
        if not dest.is_file():
            temp=dest.with_suffix('.partial')
            with urlopen('https://huggingface.co/ggerganov/whisper.cpp/resolve/main/'+model,timeout=120) as response, temp.open('wb') as out:
                shutil.copyfileobj(response,out,1048576)
            if digest(temp)!=sha: raise ValueError('Invalid download '+name)
            temp.replace(dest)
        if digest(dest)!=sha: raise ValueError('Invalid model '+name)

def pack():
    with open('Nocturna.apk','rb') as src, gzip.open('tools/signed-layout.gz','wb',compresslevel=1) as out:
        for offset,size,name in sorted(regions('Nocturna.apk')):
            out.write(src.read(offset-src.tell()))
            src.seek(size,1)
            while size:
                length=min(size,1048576)
                out.write(bytes(length))
                size-=length
        shutil.copyfileobj(src,out)
    Path('SHA256SUMS').write_text(digest('Nocturna.apk')+'  Nocturna.apk\n')

def restore():
    fetch()
    temp=Path('assembled.tmp')
    with gzip.open('tools/signed-layout.gz','rb') as src,temp.open('wb') as out:
        shutil.copyfileobj(src,out,1048576)
    with temp.open('r+b') as out:
        for offset,size,name in list(regions(temp)):
            if os.stat(name).st_size!=size: raise ValueError('Wrong model size')
            out.seek(offset)
            with open(name,'rb') as src: shutil.copyfileobj(src,out,1048576)
    if digest(temp)!=Path('SHA256SUMS').read_text().split()[0]: raise ValueError('Invalid signed package')
    temp.replace('Nocturna.apk')

if __name__=='__main__':
    {'pack':pack,'restore':restore,'fetch':fetch}[sys.argv[1]]()
