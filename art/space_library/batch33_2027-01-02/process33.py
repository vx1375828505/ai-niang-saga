import base64,json,hashlib,glob
from pathlib import Path
from PIL import Image,ImageDraw
import numpy as np
from scipy import ndimage
def matte(src,dst):
 im=Image.open(src).convert("RGB"); a=np.asarray(im).astype(np.int16)
 border=np.concatenate([a[:8].reshape(-1,3),a[-8:].reshape(-1,3),a[:,:8].reshape(-1,3),a[:,-8:].reshape(-1,3)])
 bg=np.median(border,axis=0); dist=np.abs(a-bg).max(2); cand=dist<=42
 lab,n=ndimage.label(cand); el=np.unique(np.concatenate([lab[0],lab[-1],lab[:,0],lab[:,-1]])); el=el[el>0]
 bgmask=np.isin(lab,el); alpha=np.where(bgmask,0,255).astype(np.uint8)
 dil=ndimage.binary_dilation(bgmask,iterations=2); band=dil&~bgmask
 feather=np.clip((dist.astype(np.float32)-10)/50.0,0.15,1.0)*255
 alpha[band]=np.minimum(alpha[band],feather[band].astype(np.uint8))
 dst.parent.mkdir(parents=True,exist_ok=True)
 Image.fromarray(np.dstack([np.asarray(im),alpha]),"RGBA").save(dst,"WEBP",quality=90,method=4)
 # also PNG for libGDX
 Image.fromarray(np.dstack([np.asarray(im),alpha]),"RGBA").save(dst.with_suffix(".png"),"PNG")
 chk=Image.open(dst).convert("RGBA"); al=np.asarray(chk)[:,:,3]; ys,xs=np.where(al>10)
 return {"alpha_coverage_pct":round(float((al>10).mean()*100),2),"alpha_bbox":[int(xs.min()),int(ys.min()),int(xs.max()),int(ys.max())],"corner_alpha":[int(al[0,0]),int(al[0,-1]),int(al[-1,0]),int(al[-1,-1])]}
AB=Path.home()/"workspace/ai-niang-batch33-icons"
ZB=Path.home()/"workspace/zombie-remake/repo/assets_hd/space_library/batch33_2027-01-02"
seen={}
def save(name,img):
 name=name.removesuffix(".webp")
 base=ZB if "kid_walkseq" in name else AB
 dst=base/"raw"/f"{name}.webp"; dst.parent.mkdir(parents=True,exist_ok=True); dst.write_bytes(img); seen[name]=dst
for f in ["bIdjIT","EMF2M3"]:
 data=base64.b64decode(json.load(open(f"/tmp/jarvis-tool-output-{f}.json"))["data"]["base64"]); i=0
 while i<len(data):
  j=data.index(b"\n",i); name,length=data[i:j].decode().rsplit(" ",1); length=int(length)
  save(name,data[j+1:j+1+length]); i=j+1+length
for fp in glob.glob("/tmp/jarvis-tool-output-*.json"):
 try: d=json.load(open(fp))["data"]
 except: continue
 if isinstance(d,dict) and "base64" in d and ("name" in d or "filename" in d):
  nm=d.get("name") or d.get("filename")
  if nm and nm.startswith("batch33_"): save(nm,base64.b64decode(d["base64"]))
print("seen",len(seen),sorted(seen))
rows=[]
for name in sorted(seen):
 src=seen[name]; im=Image.open(src); w,h=im.size
 proj="zombie" if "kid" in name else "ai-niang"
 dst=(ZB if proj=="zombie" else AB)/"transparent"/f"{name}.webp"
 r=matte(src,dst); bb=r["alpha_bbox"]
 rows.append({"name":name,"project":proj,"size":[w,h],"raw_bytes":src.stat().st_size,"raw_sha256":hashlib.sha256(src.read_bytes()).hexdigest(),**r,"edge_touch":{"left":bb[0]<=1,"top":bb[1]<=1,"right":bb[2]>=w-2,"bottom":bb[3]>=h-2},"subject_h":bb[3]-bb[1]+1,"subject_w":bb[2]-bb[0]+1,"foot_y":bb[3],"anchor_x_ratio":round((bb[0]+bb[2])/2/w,4),"anchor_y_ratio":round(bb[3]/h,4)})
 print(name,w,h,r["alpha_coverage_pct"],bb)
(AB/"rows.json").write_text(json.dumps(rows,ensure_ascii=False,indent=1))
for proj,base in [("ai",AB),("zombie",ZB)]:
 names=sorted(n for n in seen if (("kid" in n)==(proj=="zombie")))
 cols=6; tw,th=360,400
 sheet=Image.new("RGB",(cols*tw,((len(names)+cols-1)//cols)*th),(190,190,190)); dr=ImageDraw.Draw(sheet)
 for i,n in enumerate(names):
  im=Image.open(base/"transparent"/f"{n}.webp").convert("RGBA"); im.thumbnail((tw-8,th-30))
  x,y=(i%cols)*tw,(i//cols)*th; sheet.paste(im,(x+(tw-im.width)//2,y+2),im)
  dr.rectangle([x,y+th-24,x+tw,y+th],fill=(0,0,0)); dr.text((x+4,y+th-18),n,fill=(255,255,0))
 sheet.save(base/f"contact_batch33_{proj}.jpg",quality=82); print("contact",proj,len(names))
