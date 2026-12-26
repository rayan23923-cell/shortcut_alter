# Builds core/src/test/resources/wake/embeddings.tsv and DefaultSpeechMean from espeak-ng clips
# (tools/wake/make_voices.sh) through openWakeWord's TFLite port of Google's speech_embedding.
# Needs: pip install ai-edge-litert numpy; the two .tflite files from app/src/main/assets/wake/.
import numpy as np, glob, wave
from ai_edge_litert.interpreter import Interpreter
M=Interpreter('app/src/main/assets/wake/melspectrogram.tflite'); E=Interpreter('app/src/main/assets/wake/embedding_model.tflite')
def run(it,x):
    it.resize_tensor_input(0,list(x.shape),strict=True); it.allocate_tensors(); it.set_tensor(it.get_input_details()[0]['index'],x); it.invoke(); return it.get_tensor(it.get_output_details()[0]['index'])
def load(f): return np.frombuffer(wave.open(f).readframes(10**8),dtype=np.int16)
def trim(x):
    a=np.abs(x.astype(float)); idx=np.where(a>a.max()*0.05)[0]; return x[idx[0]:idx[-1]+1]
rng=np.random.default_rng(1)
def embed(pcm):
    s=run(M,pcm.astype(np.float32)[None]).squeeze()/10+2
    w=np.array([s[i:i+76] for i in range(0,s.shape[0]-75,8)])[...,None].astype(np.float32)
    return run(E,w).reshape(len(w),96)
wend=lambda i:160*(8*i+75)+480
def clip(f):
    x=trim(load(f)); pad=lambda n:rng.normal(0,30,n).astype(np.int16)
    pcm=np.concatenate([pad(12000),x,pad(4000)]); e=embed(pcm); end=12000+len(x)
    sel=[i for i in range(len(e)) if end-1900<=wend(i)<=end+4000]
    return e[sel]
neg=sorted(glob.glob('neg_*.s16.wav'),key=lambda f:int(f.split('_')[1].split('.')[0]))
pos=sorted(glob.glob('pos_*.s16.wav'))
train_neg=neg[:30]; test_neg=neg[30:]
noise=embed(rng.normal(0,30,32000).astype(np.int16))
bg=np.concatenate([clip(f) for f in train_neg]+[noise])
mean=bg.mean(0)
open('/tmp/mean.txt','w').write(',\n'.join(', '.join(f'{v:.5f}f' for v in mean[i:i+8]) for i in range(0,96,8)))
C={f:clip(f) for f in pos+test_neg}
def norm(e): e=e-mean; return e/np.linalg.norm(e,axis=1,keepdims=True)
enroll=['pos_ar+m1_160_55.s16.wav','pos_ar+m1_130_35.s16.wav','pos_ar+m1_190_55.s16.wav']
def score(f):
    s=sorted([(norm(C[f])@norm(C[t]).T).max() for t in enroll],reverse=True); return (s[0]+s[1])/2
print('same',[round(float(score(f)),3) for f in pos if 'ar+m1_' in f and f not in enroll])
oth=[score(f) for f in pos if 'ar+m1_' not in f]; print('others pct', np.round(np.percentile(oth,[0,10,50]),3))
ns=sorted([float(score(f)) for f in test_neg],reverse=True); print('neg', np.round(ns[:5],3), 'median', round(np.median(ns),3))
# fixture
with open('core/src/test/resources/wake/embeddings.tsv','w') as out:
    out.write('# clip\tkind\tframes (96 values each, ; between frames). From espeak-ng voices through Google speech_embedding (tools/wake/make_fixture.py).\n')
    for f in [p for p in pos if 'ar+m1_' in p or 'ar+f2_' in p or 'ar+m3_' in p]+test_neg:
        kind='name' if f.startswith('pos') else 'other'
        out.write(f"{f.replace('.s16.wav','')}\t{kind}\t"+';'.join(','.join(f'{v:.3f}' for v in fr) for fr in C[f])+'\n')
