"""A small runner for the Supertonic 3 voice model (Supertone, OpenRAIL-M); needs onnxruntime, numpy."""
import json,pathlib,unicodedata,numpy as np,onnxruntime as ort
class Super:
    def __init__(s,folder,threads=0):
        s.d=pathlib.Path(folder); o=ort.SessionOptions(); o.intra_op_num_threads=threads
        s.dp,s.te,s.ve,s.vo=(ort.InferenceSession(str(s.d/(n+'.onnx')),o,providers=['CPUExecutionProvider']) for n in('duration_predictor','text_encoder','vector_estimator','vocoder'))
        c=json.load(open(s.d/'tts.json')); s.rate=c['ae']['sample_rate']; s.k=c['ttl']['chunk_compress_factor']; s.chunk=c['ae']['base_chunk_size']*s.k; s.dim=c['ttl']['latent_dim']*s.k
        s.index=json.load(open(s.d/'unicode_indexer.json')); s.styles={}
    def style(s,name):
        if name not in s.styles:
            j=json.load(open(s.d/(name+'.json'))); s.styles[name]=[np.array(j[k]['data'],'float32').reshape(j[k]['dims']) for k in('style_ttl','style_dp')]
        return s.styles[name]
    def ids(s,text): return [s.index[ord(c)] for c in unicodedata.normalize('NFKD',f'<ar>{text}</ar>')]
    def say(s,text,voice,speed=.9,steps=16,seed=0):
        """one sentence -> sound (float32), ending in silence"""
        ttl,dp=s.style(voice); i=np.array([s.ids(text)],'int64'); m=np.ones((1,1,i.shape[1]),'float32')
        d=s.dp.run(None,{'text_ids':i,'style_dp':dp,'text_mask':m})[0]/speed; e=s.te.run(None,{'text_ids':i,'style_ttl':ttl,'text_mask':m})[0]
        n=int(np.ceil(float(d.max())*s.rate/s.chunk)); x=np.random.default_rng(seed).standard_normal((1,s.dim,n)).astype('float32'); lm=np.ones((1,1,n),'float32')
        for k in range(steps): x=s.ve.run(None,{'noisy_latent':x,'text_emb':e,'style_ttl':ttl,'text_mask':m,'latent_mask':lm,'current_step':np.array([k],'float32'),'total_step':np.array([steps],'float32')})[0]
        return s.vo.run(None,{'latent':x})[0].ravel()[:int(float(d.max())*s.rate)]
