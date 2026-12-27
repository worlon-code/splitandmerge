from PIL import Image, ImageDraw
import glob,os,sys
def sheet(files,out,cols,w):
    ims=[]
    for f in files:
        im=Image.open(f).convert('RGB'); h=int(im.height*w/im.width); ims.append((os.path.basename(f),im.resize((w,h))))
    H=max(i.height for _,i in ims)+24
    rows=(len(ims)+cols-1)//cols
    S=Image.new('RGB',(cols*(w+10),rows*H),(255,0,255))
    d=ImageDraw.Draw(S)
    for k,(n,i) in enumerate(ims):
        x=(k%cols)*(w+10); y=(k//cols)*H
        d.rectangle([x,y,x+w,y+23],fill=(0,0,0)); d.text((x+4,y+6),n,fill=(255,255,255)); S.paste(i,(x,y+24))
    S.save(out)
fs=sorted(glob.glob('wk_51995725419/app-walkthrough-branch-34/screenshots/*.png'))
print(len(fs), Image.open(fs[3]).size)
for i in range(0,len(fs),12):
    sheet(fs[i:i+12],f'sheet{i//12:02d}.png',6,300)
