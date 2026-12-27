import sys,glob
exec(open('sheets.py').read().split("fs=sorted")[0])
a=sys.argv
sheet(sorted(glob.glob(a[1])),a[2],int(a[3]),int(a[4]))
