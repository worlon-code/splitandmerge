S=<scratch>
O=D:/Repos/splitandmerge/AI/plans/2026-12-27-redesign
E="/c/Program Files (x86)/Microsoft/Edge/Application/msedge.exe"
rm -rf $O/renders; mkdir -p $O/renders
for k in $(cat $S/names.txt | tr -d '\r'); do
 "$E" --headless=new --disable-gpu --hide-scrollbars --user-data-dir="<scratch>/edge" --window-size=$([[ $k == main_* || $k == portrait ]] && echo 1600 || echo 1108),3400 --screenshot="$O/renders/$k.png" "file:///$O/_r_$k.html" >/dev/null 2>&1
done
python - <<'P'
from PIL import Image, ImageChops
import glob
for f in glob.glob('D:/Repos/splitandmerge/AI/plans/2026-12-27-redesign/renders/*.png'):
    im=Image.open(f).convert('RGB'); bg=Image.new('RGB',im.size,im.getpixel((2,im.height-2)))
    bb=ImageChops.difference(im,bg).getbbox()
    h=min(im.height,bb[3]+10)
    if h>=3395: print('CLIPPED',f)
    im.crop((0,0,im.width,h)).save(f,optimize=True)
P
rm $O/_r_*.html
