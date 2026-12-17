# Monta o leitor. Os textos e capas ficam numa pasta PRIVADA (fora deste repositório).
#   PRIVADO=/pasta python3 leitor/build.py
# Gera: index.html (leitor vazio), conteudo.enc (leitor com novels, criptografado) e versao.json
import re,html,os,io,base64,json,gzip,hashlib
RAIZ=os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PRIVADO=os.environ.get('PRIVADO',RAIZ+'/../novels')
VERSAO=5 # aumente a cada atualização de conteúdo ou visual
APP=5    # versionCode do APK mais novo
os.chdir(PRIVADO)
NOVELS=json.load(open('novels.json'))
def capa(nv):
    # capa: salve a imagem como capas/<id>.png ou .jpg
    for e in ('png','jpg','jpeg','webp'):
        f=f"capas/{nv['id']}.{e}"
        if os.path.exists(f):
            from PIL import Image,ImageOps
            o=io.BytesIO();ImageOps.fit(Image.open(f).convert('RGB'),(720,960)).save(o,'JPEG',quality=84)
            return f'<img class="capa" alt="" src="data:image/jpeg;base64,{base64.b64encode(o.getvalue()).decode()}">'
    return f'<div class="capa semcapa" aria-hidden="true"><span>{nv["titulo"]}</span></div>'
SYS=dict(S=('st','Status'),M=('mi','Missão'),X=('xp','Experiência'),P=('al','Alerta'))
def inl(s): return re.sub(r'\*(.+?)\*',r'<em>\1</em>',html.escape(s,quote=False))
def corpo(ls,falas):
    out=[];cur=None;buf=[]
    def flush():
        nonlocal cur,buf
        if cur:
            k,n=SYS[cur];out.append(f'<div class="sis {k}"><b>{n}</b>'+''.join(f'<p>{inl(x)}</p>' for x in buf)+'</div>')
        cur=None;buf=[]
    for l in ls:
        m=re.match(r'([SMXP])> (.*)',l)
        if m:
            if m[1]!=cur: flush();cur=m[1]
            buf.append(m[2]);continue
        flush()
        f=re.match(r'([A-Z]\d?): (.*)',l)
        if f: n,c=falas[f[1]];out.append(f'<p class="fala"><span class="nome {c}">{n}:</span> {inl(f[2])}</p>')
        elif l=='* * *': out.append('<hr>')
        else: out.append(f'<p>{inl(l)}</p>')
    flush();return '\n'.join(out)
est='';arts='';pags=''
for nv in NOVELS:
    lista='';n=0;caps=[]
    for vt,fs in nv['vols']:
        lista+=f'<h3>{vt}</h3><ol start="{n+1}">'
        txt='\n'.join(open(f).read().strip() for f in fs)
        for c in re.split(r'^# ',txt,flags=re.M)[1:]:
            t,*ls=c.strip().split('\n');n+=1;i=f"{nv['id']}-{n}"
            lista+=f'<li><a href="#{i}"><i>{n}</i><span>{t}</span></a></li>'
            caps.append((i,n,t,corpo([x for x in ls if x.strip()],nv['falas'])))
        lista+='</ol>'
    k=capa(nv)
    est+=f'<a class="cartao" href="#n-{nv["id"]}" data-id="{nv["id"]}" data-total="{n}">{k}<strong>{nv["titulo"]}</strong><small>{n} capítulos</small></a>'
    pags+=f'<section class="novel" id="n-{nv["id"]}" data-id="{nv["id"]}" data-t="{nv["titulo"]}"><div class="topo">{k}<div><h1>{nv["titulo"]}</h1><a class="botao" href="#{caps[0][0]}">Começar a ler</a></div></div><p>{nv["sin"]}</p>{lista}</section>'
    for k,(i,n,t,b) in enumerate(caps):
        ant=f'<a href="#{caps[k-1][0]}">Anterior</a>' if k else f'<a href="#n-{nv["id"]}">Capítulos</a>'
        pro=f'<a class="botao" href="#{caps[k+1][0]}">Próximo capítulo</a>' if k+1<len(caps) else f'<a class="botao" href="#n-{nv["id"]}">Voltar aos capítulos</a>'
        arts+=f'<article id="{i}" data-novel="{nv["id"]}" data-t="{n}. {t}"><p class="num">Capítulo {n}</p><h1>{t}</h1>{b}<nav class="pe">{ant}{pro}</nav></article>'
mod=open(RAIZ+'/leitor/modelo.html').read()
def pagina(v,e,p,a): return mod.replace('{{VER}}',str(v)).replace('{{EST}}',e).replace('{{PAGS}}',p).replace('{{ARTS}}',a)
cheio=pagina(VERSAO,est,pags,arts)
open('Leitor de Novels.html','w').write(cheio)
open(RAIZ+'/index.html','w').write(pagina(0,'','',''))
from cryptography.hazmat.primitives.ciphers.aead import AESGCM
if not os.path.exists('conteudo.chave'):
    with open(os.open('conteudo.chave',os.O_CREAT|os.O_WRONLY,0o600),'w') as f: f.write(os.urandom(32).hex())
chave=bytes.fromhex(open('conteudo.chave').read().strip())
nonce=os.urandom(12)
open(RAIZ+'/conteudo.enc','wb').write(nonce+AESGCM(chave).encrypt(nonce,gzip.compress(cheio.encode(),9),None))
json.dump(dict(conteudo=VERSAO,app=APP),open(RAIZ+'/versao.json','w'))
