import io, os, sys, html

OUT = 'D:/Repos/splitandmerge/AI/plans/2026-12-27-redesign/'

# ---------------- icons (own simple 24x24 paths) ----------------
P = {
 'home':'M4 11l8-7 8 7v9h-5v-6H9v6H4z', 'jobs':'M4 6h2v2H4zM9 6h11v2H9zM4 11h2v2H4zM9 11h11v2H9zM4 16h2v2H4zM9 16h11v2H9z',
 'gear':'M12 8a4 4 0 100 8 4 4 0 000-8zm9 5.5v-3l-2.4-.5-.7-1.6 1.3-2-2.1-2.2-2 1.4-1.7-.7L13 2.5h-3l-.5 2.4-1.6.7-2-1.3-2.2 2.1 1.4 2-.7 1.7L2 10.5v3l2.4.5.7 1.6-1.3 2 2.1 2.2 2-1.4 1.7.7.4 2.4h3l.5-2.4 1.6-.7 2 1.3 2.2-2.1-1.4-2 .7-1.7z',
 'cut':'M11 21v-8L5.8 7.8 4 9.6V4h5.6L7.8 5.8 13 11v10zM15 9l1.2-1.2L14.400 6H20v5.6l-1.8-1.8L17 11z',
 'merge':'M11 3l-5 5h4v5l-6 6 1.6 1.6L12 14.2l6.4 6.4L20 19l-6-6V8h4z',
 'ff':'M3 6l9 6-9 6zM12 6l9 6-9 6z', 'flag':'M5 3h10l.5 2H20v10h-7l-.5-2H7v8H5z',
 'edit':'M3 17.2V21h3.8L18 9.8 14.2 6zM20.7 7a1 1 0 000-1.4l-2.3-2.3a1 1 0 00-1.4 0l-1.8 1.8 3.7 3.7z',
 'folder':'M3 5h6l2 2h10v12H3z', 'check':'M9 16.2L4.8 12l-1.4 1.4L9 19 21 7l-1.4-1.4z',
 'ok':'M12 2a10 10 0 100 20 10 10 0 000-20zm-2 15l-5-5 1.4-1.4L10 14.2l7.6-7.6L19 8z',
 'close':'M19 6.4L17.6 5 12 10.6 6.4 5 5 6.4 10.6 12 5 17.6 6.4 19 12 13.4 17.6 19 19 17.6 13.4 12z',
 'back':'M20 11H7.8l5.6-5.6L12 4l-8 8 8 8 1.4-1.4L7.8 13H20z',
 'film':'M3 4h18v16H3zm2 2v2h2V6zm0 4v4h2v-4zm0 6v2h2v-2zM17 6v2h2V6zm0 4v4h2v-4zm0 6v2h2v-2z',
 'play':'M8 5v14l11-7z', 'share':'M18 16a3 3 0 00-2 .8L8.9 12.7a3 3 0 000-1.4l7-4.1A3 3 0 1015 5l.1.7-7 4.1a3 3 0 100 4.4l7.1 4.2-.1.6a2.9 2.9 0 102.9-3z',
 'del':'M6 19a2 2 0 002 2h8a2 2 0 002-2V7H6zM19 4h-3.5l-1-1h-5l-1 1H5v2h14z', 'plus':'M11 5h2v6h6v2h-6v6h-2v-6H5v-2h6z',
 'more':'M12 8a2 2 0 100-4 2 2 0 000 4zm0 2a2 2 0 100 4 2 2 0 000-4zm0 6a2 2 0 100 4 2 2 0 000-4z',
 'drag':'M4 9h16v2H4zM4 13h16v2H4z', 'info':'M12 2a10 10 0 100 20 10 10 0 000-20zm1 15h-2v-6h2zm0-8h-2V7h2z',
 'warn':'M1 21h22L12 2zm12-3h-2v-2h2zm0-4h-2v-4h2z', 'chev':'M9 6l6 6-6 6-1.4-1.4L12.2 12 7.6 7.400z',
 'retry':'M17.6 6.4A8 8 0 1019.700 14h-2.100A6 6 0 1112 6c1.700 0 3.100.7 4.200 1.800L13 11h7V4z',
 'up':'M4 12l1.4 1.4L11 7.800V20h2V7.800l5.600 5.600L20 12l-8-8z', 'video':'M3 6h12v4l6-4v12l-6-4v4H3z',
}
def i(n, cls=''):
    return f'<svg class="i {cls}" viewBox="0 0 24 24"><path d="{P[n]}"/></svg>'

# ---------------- components ----------------
def top(title, lead='back', trail='', sub=''):
    l = f'<span class="ib">{i(lead)}</span>' if lead else ''
    s = f'<small>{sub}</small>' if sub else ''
    return f'<header class="top">{l}<div class="tt">{title}{s}</div>{trail}</header>'
def ib(n): return f'<span class="ib">{i(n)}</span>'
def card(body, cls=''): return f'<div class="card {cls}">{body}</div>'
def row(lead, title, sub='', trail='', cls=''):
    l = f'<span class="lead">{i(lead)}</span>' if lead else ''
    s = f'<small>{sub}</small>' if sub else ''
    return f'<div class="row {cls}">{l}<div class="rt"><b>{title}</b>{s}</div>{trail}</div>'
def chip(t, cls=''): return f'<span class="chip {cls}">{t}</span>'
def btn(t, kind='f', icon=None): return f'<span class="btn {kind}">{i(icon) if icon else ""}{t}</span>'
def bar(*b, note=''):
    n = f'<p class="note">{note}</p>' if note else ''
    return f'<div class="bar">{n}<div class="btns">{"".join(b)}</div></div>'
def seg(items, sel): return '<div class="seg">' + ''.join(f'<span class="{"on" if k==sel else ""}">{(i("check") if k==sel else "")}{t}</span>' for k,t in enumerate(items)) + '</div>'
def h(t, act=''): return f'<div class="h">{t}<span>{act}</span></div>'
def sw(on): return f'<span class="sw {"on" if on else ""}"></span>'
def box(on): return f'<span class="cb {"on" if on else ""}">{i("check") if on else ""}</span>'
def radio(on): return f'<span class="rd {"on" if on else ""}"></span>'
def field(label, value, suffix=''): return f'<div class="fld"><label>{label}</label><span>{value}</span><em>{suffix}</em></div>'
def prog(p): return f'<div class="pg"><i style="width:{p}%"></i></div>'
def kv(rows): return '<dl>' + ''.join(f'<dt>{k}</dt><dd>{v}</dd>' for k,v in rows) + '</dl>'
def banner(icon, title, text, cls=''): return f'<div class="banner {cls}">{i(icon)}<div><b>{title}</b><small>{text}</small></div></div>'
def timeline(labels, cls=''): return '<div class="tl '+cls+'">' + ''.join(f'<span style="flex:{f}">{t}</span>' for t,f in labels) + '</div>'
def ticks(n): return '<div class="ticks">' + '<i></i>'*n + '</div>'

NAV = [('home','Home'),('jobs','Jobs'),('gear','Settings')]
def navbar(sel): return '<nav class="nb">' + ''.join(f'<span class="{"on" if k==sel else ""}"><u>{i(n)}</u>{t}</span>' for k,(n,t) in enumerate(NAV)) + '</nav>'
def rail(sel): return '<nav class="rail">' + ''.join(f'<span class="{"on" if k==sel else ""}"><u>{i(n)}</u>{t}</span>' for k,(n,t) in enumerate(NAV)) + '</nav>'

def phone(topbar, body, foot='', nav=None, dark=False, cls='', overlay=''):
    n = navbar(nav) if nav is not None else ''
    return f'<div class="dev ph {cls} {"dark" if dark else ""}"><div class="sb"><span>9:41</span><span>●●▮</span></div>{topbar}<main>{body}</main>{foot}{n}{overlay}</div>'
def tablet(topbar, left, right, foot='', nav=0, dark=False, cls='', overlay='', ratio='1fr 1fr', portrait=False):
    panes = f'<div class="panes" style="grid-template-columns:{ratio}"><section>{left}</section><aside>{right}</aside></div>' if right else f'<div class="panes one"><section>{left}</section></div>'
    return f'<div class="dev tb {"port" if portrait else ""} {cls} {"dark" if dark else ""}">{rail(nav)}<div class="col">{topbar}{panes}{foot}</div>{overlay}</div>'
def dialog(title, text, btns): return f'<div class="scrim"><div class="dlg"><b>{title}</b><p>{text}</p><div class="dbt">{"".join(btn(t,k) for t,k in btns)}</div></div></div>'
def sheet(body): return f'<div class="scrim bottom"><div class="sheet"><div class="grab"></div>{body}</div></div>'

# ================= DIRECTION A  "Guided" =================
def tiles(wide=False):
    T=[('cut','Split','Cut one or many videos'),('merge','Merge','Join parts back'),('ff','Smooth seeking','Fix slow jumping'),('flag','Default tracks','Audio & subtitles'),('edit','Rename','Clean up titles')]
    return '<div class="tiles">' + ''.join(f'<div class="tile t{k}"><span>{i(n)}</span><b>{t}</b><small>{s}</small></div>' for k,(n,t,s) in enumerate(T)) + '</div>'
running = card(row('cut','Sample Movie One','Splitting part 2 of 3 · 4 min left', chip('60%','pri'))+prog(60),'hero')
def jobrow(icon,name,sub,state,cls='ok',sel=False): return row(icon,name,sub,chip(state,cls),'job'+(' sel' if sel else ''))
recent = (jobrow('ff','Holiday Trip (smooth)','Smooth seeking · 3.1 GB · 20:14','Done')
 + jobrow('cut','Nature Series S01E02','Split into 4 · 8.6 GB · 18:02','Failed','err')
 + jobrow('merge','City Walk','Merge of 3 · 5.2 GB · Yesterday','Done')
 + jobrow('flag','12 files in "Series"','Default tracks · Yesterday','Done'))
lib_body = tiles() + h('Now') + running + h('Recent','See all') + recent

def A_library(dark=False, empty=False):
    body = lib_body if not empty else tiles() + '<div class="empty">'+i('film')+'<b>No jobs yet</b><small>Pick a task above. Your videos are never changed by Split, Merge or Smooth seeking.</small></div>'
    return phone(top('Video Splitter',None), body, nav=0, dark=dark)
detail = card(row('cut','Nature Series S01E02','Split · Failed at 18:02',chip('Failed','err'))+banner('warn','The app was closed before this job was done','2 of 4 parts are finished. Resume makes only the rest.','err')
  + kv([('Source','8.6 GB · 0:58:20'),('Parts','4 · about 2.2 GB each'),('Folder','Movies / Split')]) + '<div class="btns">'+btn('Resume','f','play')+btn('Start over','o')+btn('Delete','t','del')+'</div>')
def T_library(dark=False, portrait=False):
    left = h('Start')+tiles()+h('Now')+running+h('Recent','See all')+recent.replace('class="row job"','class="row job sel"',2).replace('class="row job sel"','class="row job"',1)
    return tablet(top('Video Splitter',None), left, h('Job details')+detail, dark=dark, ratio='1.15fr 1fr', portrait=portrait)

# split
filecard = card(row('video','Sample Movie One (2025).mkv','14.2 GB · 2:11:04 · 1080p HEVC · 2 audio · 3 subtitles', ib('chev')))
def exactsw(on): return card(row(None,'Exact byte copy','Joins back bit for bit. Parts do not play alone.', sw(on)), 'exact on' if on else 'exact')
def howto(by): return h('How to split') + seg(['By number','By size'], 0 if by=='number' else 1)
def stepper(n): return f'<div class="step"><span>−</span><div><b>{n}</b><small>parts · tap to type</small></div><span>+</span></div>'
def sizerow(v, unit='GB'): return '<div class="sizerow">'+field('Largest part',v)+seg(['MB','GB'], 0 if unit=='MB' else 1)+'</div>'
preview = card('<b>About 3 parts · 4.7 GB each</b>' + timeline([('1 · 0:43',1),('2 · 0:44',1),('3 · 0:44',1)]) + '<small>Cuts land on the nearest keyframe. Nothing is re-encoded.</small>','tonal')
cap = card(row(None,'Also keep each part under','For drives or apps with a file limit', sw(False)))
saverow = row('folder','Save to','Movies / Split · 212 GB free','<span class="link">Change</span>','boxed')
outbyte = field('Name','Sample Movie One') + saverow
outopts = outbyte + row('flag','Audio & subtitles','All 5 tracks kept','<span class="link">Choose</span>','boxed')
split_left = filecard + exactsw(False) + howto('number') + stepper(3) + cap
def byte_left(by):
    return filecard + exactsw(True) + banner('warn','These parts will not play on their own','Merge them all in this app to get the original back.','warn') + howto(by) + (stepper(4) if by=='number' else sizerow('4'))
def byte_preview(by):
    if by=='number': return card('<b>4 parts · 3.55 GB each</b>'+timeline([('1',1),('2',1),('3',1),('4',1)])+'<small>All tracks are in the parts. Nothing is changed.</small>','tonal')
    return card('<b>4 parts · 3 × 4 GB + 2.2 GB</b>'+timeline([('4 GB',4),('4 GB',4),('4 GB',4),('2.2',2.2)])+'<small>All tracks are in the parts. Nothing is changed.</small>','tonal')
def A_split(dark=False):
    return phone(top('Split'), split_left+preview+h('Output')+outopts, bar(btn('Start split · 3 parts','f','cut')), dark=dark)
def T_split(dark=False, portrait=False):
    return tablet(top('Split'), split_left, h('Preview')+preview+h('Output')+outopts+btn('Start split · 3 parts','f','cut'), dark=dark, portrait=portrait)
def A_byte(by, dark=False):
    return phone(top('Split'), byte_left(by)+byte_preview(by)+h('Output')+outbyte, bar(btn('Start split · 4 parts','f','cut')), dark=dark)
def T_byte(by):
    return tablet(top('Split'), byte_left(by), h('Preview')+byte_preview(by)+h('Output')+outbyte+btn('Start split · 4 parts','f','cut'))

# smooth
def vid(on,name,sub,tag,cls): return row(None,name,sub,chip(tag,cls),'boxed').replace('<div class="rt">',box(on)+'<div class="rt">')
pick = '<div class="btns">'+btn('Add videos','n','plus')+btn('Add folder','n','folder')+'</div>'
vids = vid(True,'Holiday Trip.mkv','Jumps up to 30 s apart · 3.0 GB','Needs it','warnc')+vid(True,'City Walk.mp4','Jumps up to 20 s apart · 1.2 GB','Needs it','warnc')+vid(False,'Nature Clip.mkv','Jumps at most 1 s apart · 900 MB','Smooth','ok')+vid(False,'Broken file.mkv','This file can\'t be read','Left out','err')
why = banner('info','Makes a new copy that jumps at once','Only the picture is encoded again. Your original stays as it is.  Learn more')
qual = h('New picture') + seg(['Smaller','Same size','Better'],1) + '<p class="note">About as large as the original. You will hardly see a difference.</p>'
save = row('folder','Save to','Movies / Smooth · 212 GB free','<span class="link">Change</span>','boxed')
est = card('<div class="stats"><div><b>≈ 42 min</b><small>on this device</small></div><div><b>≈ 4.2 GB</b><small>new files</small></div></div><small>Runs in the background. Keep it charging; it can get warm.</small>','tonal')
def A_smooth(dark=False):
    return phone(top('Smooth seeking'), why+pick+vids+qual+save, bar(btn('Start 2 videos','f','ff'), note='≈ 42 min · 4.2 GB · keep the phone charging'), dark=dark)
def T_smooth(dark=False, portrait=False):
    return tablet(top('Smooth seeking'), pick+vids, why+qual+h('Output')+save+est+btn('Start 2 videos','f','ff'), dark=dark, portrait=portrait)

# settings
def srow(ic,t,s,tr=''): return row(ic,t,s,tr or ib('chev'),'set')
def dpick(sel):
    def one(k,name,sub):
        mini = '<span class="mini m%s"><i></i><i></i><i></i></span>' % ('a' if k==0 else 'b')
        return f'<span class="dp {"on" if sel==k else ""}">{mini}<b>{radio(sel==k)} {name}</b><small>{sub}</small></span>'
    return '<div class="dpick">'+one(0,'Guided','Default')+one(1,'Cutting room','Timeline look')+'</div>'
g_general = h('Appearance') + card('<b class="pad">Design</b>'+dpick(0)+'<b class="pad">Light or dark</b>'+seg(['System','Light','Dark'],0),'list') + h('Output') + card(srow('folder','Save to','Movies / Split'),'list')
g_jobs = h('Jobs') + card(srow('cut','Largest part size','9 GB · used when you split')+row(None,'Keep screen on while working','',sw(False),'set')+row(None,'Run without battery limits','Stops the system from pausing long jobs',chip('Set up','pri'),'set')+row(None,'Keep extra file information','Slightly slower copy',sw(True),'set'),'list')
g_tools = h('Titles') + card(srow('edit','Title cleanup rules','12 of 12 on'),'list')
g_about = h('Help and about') + card(srow('info','How to use','Short guides')+srow('jobs','Diagnostic logs','Kept 7 days, never sent')+srow('info','Open source licences','')+srow('retry','Check for updates','Version 0.0.16'),'list')
def A_settings(dark=False):
    return phone(top('Settings',None), g_general+g_jobs+g_tools+g_about, nav=2, dark=dark)
def T_settings(dark=False, portrait=False):
    return tablet(top('Settings',None), g_general+g_jobs+g_tools, g_about+h('Version')+card('<b>0.0.16</b><small>You are up to date.</small>'+btn('Check for updates','n','retry')), nav=2, dark=dark, portrait=portrait)

# ================= DIRECTION B  "Cutting room" =================
def B_dock(): return '<div class="dock">'+i('cut')+'<div><b>Sample Movie One · 60%</b>'+prog(60)+'</div>'+i('close')+'</div>'
def brow(ic,name,sub,state,cls): return f'<div class="brow {cls}"><i></i><div><b>{name}</b><small>{sub}</small></div><em>{state}</em></div>'
blist = ('<div class="day">Today</div>'+brow('ff','Holiday Trip (smooth)','Smooth · 3.1 GB · 20:14','Done','ok')+brow('cut','Nature Series S01E02','Split 2/4 · 8.6 GB · 18:02','Resume','err')
  +'<div class="day">Yesterday</div>'+brow('merge','City Walk','Merge 3 parts · 5.2 GB','Done','ok')+brow('flag','12 files in "Series"','Default tracks','Done','ok')+brow('cut','Weekend Vlog','Split 2 · 4.0 GB','Done','ok'))
bfilter = '<div class="chips">'+chip('All','sel')+chip('Running 1')+chip('Failed 1')+chip('Split')+chip('Merge')+chip('Smooth')+'</div>'
bfab = '<span class="bfab">'+i('plus')+'New</span>'
def B_library(dark=True, menu=False):
    return phone(top('Jobs',None,ib('gear')), bfilter+blist, B_dock(), dark=dark, cls='B', overlay=bfab)
def T_B_library(dark=True):
    r = h('Nature Series S01E02')+timeline([('done',1),('done',1),('to do',1),('to do',1)],'st')+card(kv([('State','Stopped: app was closed'),('Source','8.6 GB · 0:58:20'),('Folder','Movies / Split')]))+'<div class="btns">'+btn('Resume','f','play')+btn('Delete','o','del')+'</div>'
    return tablet(top('Jobs',None,btn('New','f','plus')), bfilter+blist, r, foot=B_dock(), dark=dark, cls='B', ratio='1fr 1.2fr')
btl = card('<div class="stats"><div><b>2:11:04</b><small>14.2 GB</small></div><div><b>3</b><small>parts</small></div><div><b>4.7 GB</b><small>each, about</small></div></div>'+timeline([('1',1),('2',1),('3',1)],'big')+'<div class="scale"><span>0:00</span><span>0:43</span><span>1:27</span><span>2:11</span></div>','tonal')
def bpresets(by, sel=True):
    items = ['2 parts','3 parts','4 parts','Type a number…'] if by=='number' else ['Under 2 GB','Under 4 GB','Type a size…']
    on = '3 parts' if by=='number' else 'Under 4 GB'
    return '<div class="chips">'+''.join(chip(t,'sel' if t==on and sel else '') for t in items)+'</div>'
def bhow(by): return seg(['By number','By size'], 0 if by=='number' else 1)
bpre = bhow('number')+bpresets('number')
def bexact(on): return card(row(None,'Exact byte copy','Parts play only after merging',sw(on)),'list'+(' on' if on else ''))
def bopts(tracks=True):
    return card(row('video','Sample Movie One (2025).mkv','1080p HEVC', ib('chev'))+(row('flag','Tracks','5 of 5 kept',ib('chev')) if tracks else '')+row('folder','Movies / Split','Name: Sample Movie One',ib('chev')),'list')
bopt = bopts()
def B_split(dark=True): return phone(top('Split'), btl+bexact(False)+bpre+bopt, bar(btn('Cut into 3 parts','f','cut')), dark=dark, cls='B')
def T_B_split(dark=True): return tablet(top('Split'), btl+bexact(False)+bpre, h('Source and output')+bopt+btn('Cut into 3 parts','f','cut'), dark=dark, cls='B', ratio='1.4fr 1fr')
def bytehero(by):
    if by=='number': return card('<div class="stats"><div><b>4</b><small>parts</small></div><div><b>3.55 GB</b><small>each</small></div><div><b>exact</b><small>copy</small></div></div>'+timeline([('1',1),('2',1),('3',1),('4',1)],'big'),'tonal')
    return card('<div class="stats"><div><b>4</b><small>parts</small></div><div><b>4 GB</b><small>largest</small></div><div><b>exact</b><small>copy</small></div></div>'+timeline([('4',4),('4',4),('4',4),('2.2',2.2)],'big'),'tonal')
def bsizeinput(by): return field('Number of parts','4') if by=='number' else sizerow('4')
def bbyte_main(by): return bytehero(by)+bexact(True)+bhow(by)+(bsizeinput(by) if by=='number' else bpresets('size')+bsizeinput(by))
def B_byte(by, dark=True): return phone(top('Split'), bbyte_main(by)+bopts(False), bar(btn('Cut into 4 parts','f','cut')), dark=dark, cls='B')
def T_B_byte(by, dark=True): return tablet(top('Split'), bbyte_main(by), h('Source and output')+bopts(False)+banner('warn','Parts will not play alone','Merge them here to get the original back.','warn')+btn('Cut into 4 parts','f','cut'), dark=dark, cls='B', ratio='1.3fr 1fr')

def ruler(name,sub,n,on=True): return card(f'<div class="rhead">{box(on)}<div><b>{name}</b><small>{sub}</small></div></div><small>Now</small>{ticks(n)}<small>After</small>{ticks(40)}')
bsm = ruler('Holiday Trip.mkv','3.0 GB · jumps 30 s apart',5)+ruler('City Walk.mp4','1.2 GB · jumps 20 s apart',8)
def B_smooth(dark=True): return phone(top('Smooth seeking',trail=ib('plus')), '<p class="note">Each mark is a place a player can jump to.</p>'+bsm+seg(['Smaller','Same','Better'],1), bar(btn('Start 2 · ≈ 42 min','f','ff')), dark=dark, cls='B')
def T_B_smooth(dark=True): return tablet(top('Smooth seeking',trail=btn('Add','n','plus')), '<p class="note">Each mark is a place a player can jump to.</p>'+bsm, h('New picture')+seg(['Smaller','Same','Better'],1)+save+est+btn('Start 2 videos','f','ff'), dark=dark, cls='B', ratio='1.4fr 1fr')
bset = ('<div class="day">Design</div>'+dpick(1)+'<div class="day">Light or dark</div>'+seg(['Auto','Light','Dark'],2)+'<div class="day">Output</div>'+card(row(None,'Folder','Movies / Split',ib('chev'))+row(None,'Size limit per part','',chip('9 GB','pri'))+row(None,'Extra file information','',sw(True)),'list')
  +'<div class="day">Long jobs</div>'+card(row(None,'Screen stays on','',sw(False))+row(None,'No battery limits','',sw(False)),'list')+'<div class="day">More</div>'+card(''.join(row(None,t,'',ib('chev')) for t in ['Title cleanup rules','How to use','Logs','Licences','Updates · 0.0.16']),'list'))
def B_settings(dark=True): return phone(top('Settings'), bset, dark=dark, cls='B')
def T_B_settings(dark=True): return tablet(top('Settings'), bset.split('<div class="day">More</div>')[0], '<div class="day">More</div>'+bset.split('<div class="day">More</div>')[1], nav=2, dark=dark, cls='B')

# ================= other screens (Direction A) =================
def S(title, main, side, foot_p='', nav=None, rnav=0, topb=None, side_title='', ov_p='', ov_t='', tfoot=None):
    tb = topb if topb is not None else top(title)
    sh = h(side_title) if side_title else ''
    # tablet: the phone's bottom buttons sit at the end of the right pane
    tact = tfoot if tfoot is not None else foot_p.replace('class="bar"','class="bar inpane"')
    return (phone(tb, main+side, foot_p, nav=nav, overlay=ov_p), tablet(tb, main, sh+side+tact if side or tact else '', nav=rnav, overlay=ov_t))

SC = []
def add(key, name, cur, curt, pair, why, curcap=None):
    SC.append((key,name,cur,curt,pair,why))

lib_empty_t = tablet(top('Video Splitter',None), h('Start')+tiles(), '<div class="empty">'+i('film')+'<b>No jobs yet</b><small>Finished and running jobs appear here.</small></div>')
add('empty','Home, no jobs yet',['p_library_empty'],['t_empty'],(A_library(empty=True),lib_empty_t),['Four stacked buttons and one grey sentence.','New: the tasks are the content; one line says originals are safe.'])

ov = dialog('Choose where new videos go','Split, merged and smoothed videos are saved in this folder. You can change it in Settings.',[('Not now','t'),('Pick folder','f')])
add('first','First run',['p_first_run'],[],S('Video Splitter',tiles(),'',topb=top('Video Splitter',None),ov_p=ov,ov_t=ov),['A dialog with no way to say "later". The notification question appears at the same moment.','New: "Not now" (asked again at first job); ask for notifications when the first job starts.','The unused full-screen Onboarding in the code is not needed: delete it.'])

addpick = card(row('video','Files you pick open here','One video → details. Several → shared settings.'))
rs = sheet(row('cut','Nature Series S01E02','Split · Failed at 18:02',chip('Failed','err'))+banner('warn','The app was closed before this job was done','2 of 4 parts are finished. Resume makes only the rest.','err')+'<span class="link">Show technical details</span>'+btn('Resume','f','play')+'<div class="btns">'+btn('Start over','o')+btn('Delete','t','del')+'</div>')
add('failed','Failed / cancelled job (details and resume)',['p_failed','p_resume'],['t_failed','t_failed_sheet'],(phone(top('Video Splitter',None),lib_body,nav=0,overlay=rs),T_library()),['Works well today; "Delete row" is developer wording.','Tablet: the pane has only "Show details", which opens a sheet repeating the same error to reach Retry.','New: tablet uses the pane only, with all actions; no sheet.'])

jobs_body = '<div class="chips">'+chip('All','sel')+chip('Running')+chip('Done')+chip('Failed')+'</div>'+h('Today')+running+recent+h('Yesterday')+jobrow('cut','Weekend Vlog','Split into 2 · 4.0 GB','Done')+jobrow('merge','Lecture 04','Merge of 2 · 1.1 GB','Cancelled','mut')
add('jobs','Jobs tab (OPTIONAL: planned as S14, not built)',['p_library'],['t_library'],S('Jobs',jobs_body,'',topb=top('Jobs',None,ib('more')),nav=1,rnav=1) if False else (phone(top('Jobs',None,ib('more')),jobs_body,nav=1), tablet(top('Jobs',None,ib('more')),jobs_body,h('Job details')+detail,nav=1)),['Finished jobs cannot be removed today; the list only grows.','Rows called "split" / "merged" with a wrapped date and no size.','NEW, optional: filters and "Clear finished" in the menu (removes rows, never files).'])

streams = h('Video')+card(row('video','HEVC · 1920×1080','8-bit · 24 fps'),'list')+h('Audio · 2')+card(row(None,'English','AAC 5.1',chip('Default','pri'))+row(None,'Japanese','AAC stereo'),'list')
subs = h('Subtitles · 3')+card(row(None,'English','Text (SRT)')+row(None,'Hindi','Text (SRT)')+row(None,'English SDH','Picture (PGS)'),'list')
head = card('<b>Sample Movie One (2025).mkv</b><div class="chips">'+chip('14.2 GB')+chip('2:11:04')+chip('1080p')+chip('MKV')+'</div>','tonal')
add('details','File details',['p_details'],['t_details'],S('Video details',head+streams,subs,foot_p=bar(btn('Split this video','f','cut'))),['Raw engine text: "matroska,webm", "h264 (#0) H264 (100)", "Language: und".','New: plain names, grouped tracks. "und" becomes "Unknown language".','Better still: fold into the Split screen (file card ›) so splitting is one step shorter.'])

add('split','Split setup (main screen, also shown in both directions above)',['p_split','p_split_byte'],['t_split'],(A_split(),T_split()),['Starts with an advanced switch ("Transport (byte-exact)"); summary is hidden under Continue.','A 2–50 slider for a number that is usually 2–5.','"Both" mode and a 9 GB field even for a 2 MB file; two folder icons on one row.'])

add('byte','Split, exact byte copy (by number and by size)',['p_split_byte'],[],(A_byte('number'),T_byte('number')),['Today: "Size Cap" or "Parts", a typed number or a size in MB/GB, no track choice.','The warning is small red text in a long paragraph.','New: the same "By number / By size" switch as a normal split; no track row, because every byte is copied.'])

tl = ''.join(row(None,a,b,'','boxed').replace('<div class="rt">',box(c)+'<div class="rt">') for a,b,c in [('English','Audio · AAC 5.1 · default',True),('Japanese','Audio · AAC stereo',True),('English','Subtitle · text',False),('Hindi','Subtitle · text',True)])
tsheet = sheet('<b>Tracks to keep</b><small>Your original video is not changed.</small>'+tl+btn('Keep 3 of 4','f'))
add('tracks','Choose tracks',['p_tracks'],[],(phone(top('Split'),split_left,bar(btn('Start split · 3 parts')),overlay=tsheet), tablet(top('Split'),split_left+h('Output')+outopts,h('Tracks to keep · 3 of 4')+tl+'<p class="note">Your original video is not changed.</p>'+btn('Done','f'))),['List expands in the middle of the form and pushes everything down.','New: bottom sheet on phone, side pane on tablet.'])

rv = sheet('<b>Ready to split</b>'+kv([('Parts','3, about 4.7 GB each'),('Save to','Movies / Split / Sample Movie One'),('Tracks','All 5'),('Time','≈ 3 min')])+'<small>Cuts move to the nearest keyframe, so times can differ slightly.</small><div class="btns">'+btn('Back','o')+btn('Start','f','cut')+'</div>')
add('confirm','Split confirm → review sheet',['p_confirm'],[],(phone(top('Split'),split_left+preview,bar(btn('Start split · 3 parts')),overlay=rv), tablet(top('Split'),split_left,h('Preview')+preview,overlay=rv)),['A whole screen repeats the form; the keyframe note is cut off under the button.','New: short sheet (can be dropped entirely: the preview already says it all).'])

def several(n,sub): return card(row('video',n,sub,ib('close'))+field('Name',n.split('.')[0]))
sv = several('Sample Movie One.mkv','14.2 GB · about 3 parts')+several('Holiday Trip.mkv','3.0 GB · about 3 parts')
sv_set = h('Same for all')+seg(['By number','By size'],0)+stepper(3)+row('folder','Save to','Movies / Split · 212 GB free','<span class="link">Change</span>','boxed')
add('several','Split several videos',['p_several'],[],S('Split 2 videos',sv,sv_set,foot_p=bar(btn('Split 2 videos','f','cut'))),['Settings come first and the video list is off screen.','New: videos first (check them), shared settings below / beside.'])

ring = '<div class="ring" style="--p:60"><div><b>60%</b><small>4 min left</small></div></div>'
pl = h('Parts')+card(row('ok','Part 1','4.7 GB · done')+row('cut','Part 2','writing · 62%',prog(62))+row('film','Part 3','waiting'),'list')
add('progress','Progress (split, merge, smooth)',['p_progress','p_waiting'],[],S('Splitting',ring+'<p class="center"><b>Sample Movie One</b><br><small>Part 2 of 3 · 118 MB/s · you can leave this screen</small></p>',pl,foot_p=bar(btn('Cancel job','o','close')),topb=top('Splitting','close')),['Title is "Processing Job"; large empty area; no list of parts (the spec has one).','Waiting job shows a 0% ring and two empty tiles. New: "Waiting for Sample Movie One" with queue position.'])
add('waiting','Waiting job',['p_waiting'],[],S('Waiting','<div class="empty">'+i('jobs')+'<b>2nd in line</b><small>Starts when "Sample Movie One" is done.</small></div>',card(row('cut','Sample Movie One','Splitting · 60%')+prog(60)),foot_p=bar(btn('Remove from queue','o','close')),topb=top('Waiting','close')),['Same screen as running, with "0%", "—" and "—".'])

parts = card(''.join(row('film',f'Part {k}',f'{s}',ib('share')) for k,s in [(1,'0:43:12 · 4.7 GB'),(2,'0:44:02 · 4.8 GB'),(3,'0:43:50 · 4.7 GB')]),'list')
add('splitres','Split result',['p_split_result'],[],S('Split done',banner('ok','3 parts saved','Movies / Split / Sample Movie One · took 2 min 41 s','okb')+parts, card('<b>Next</b><small>Check a part, or join them again.</small>'),foot_p=bar(btn('Open folder','o','folder'),btn('Merge back','f','merge')),topb=top('Split done','close')),['Good today. Missing: where the files went, total time.','"Open folder" is NEW (spec S8 lists it). Home icon becomes a close (×).'])

def mrow(k,n,s,first=False): return f'<div class="row boxed"><span class="num">{k}</span><div class="rt"><b>{n}</b><small>{s}</small></div>{ib("drag")}{ib("close")}</div>'
ml = mrow(1,'…S01E01 · <mark>part001</mark>','565 MB · 12:04')+mrow(2,'…S01E01 · <mark>part002</mark>','702 MB · 15:10')+mrow(3,'…S01E01 · <mark>part003</mark>','850 MB · 18:22')
mside = card('<b>3 parts · 45:36 · 2.1 GB</b>'+timeline([('1',12),('2',15),('3',18)])+'<small>Same codec and tracks: ready to join.</small>','tonal')+btn('Add part','n','plus')
add('mergeorder','Merge: order parts',['p_merge_order','p_merge_byte'],[],S('Merge parts',h('Parts','Sort by name')+ml,mside,foot_p=bar(btn('Next','f','chev'))),['"Add Part" button covers Continue ("Continue to Merge Con…").','Names are cut at the end, so parts 1–3 look identical. Byte parts show "0m 0s".','New: shorten the middle, keep the part number; drag handle instead of two arrows.'])
add('mergeempty','Merge: nothing picked',['p_merge_empty'],[],S('Merge parts','<div class="empty">'+i('merge')+'<b>Add the parts to join</b><small>Pick them all at once; they are sorted by number.</small>'+btn('Add parts','f','plus')+'</div>',''),['Empty sentence, disabled button and a floating button on top of it.'])
add('mergecfg','Merge: output',['p_merge_config'],[],S('Merge',field('Name','My Show S01E01')+row('folder','Save to','Movies / Merged · 212 GB free','<span class="link">Change</span>','boxed'),card(kv([('Parts','3'),('Total','2.1 GB · 45:36'),('Tracks','2 audio · 2 subtitle')]),'tonal'),foot_p=bar(btn('Start merge','f','merge'))),['Default name keeps "part001". New: strip the part suffix.','Could be merged into the order screen on tablet.'])
res = card(row('video','My Show S01E01.mkv','2.1 GB · 45:36 · MKV')+kv([('Audio','2 tracks kept'),('Subtitles','2 tracks kept'),('Saved in','Movies / Merged'),('Time taken','1 s')]))
add('mergeres','Merge result',['p_merge_result'],[],S('Merge done',banner('ok','Joined without loss','All 3 parts','okb'),res,foot_p=bar(btn('Share','o','share'),btn('Play','f','play')),topb=top('Merge done','close')),['Says "done" three times (banner, tick, heading) and needs scrolling on short screens.','Three full-width buttons become two in one row.'])
add('smooth','Smooth seeking (main screen)',['p_smooth','p_smooth_empty'],[],(A_smooth(),T_smooth()),['A six-line paragraph before anything can be done.','Verdicts are buried in wrapped small text. New: coloured chip per video.','Time and size stay next to Start.'])
add('smoothres','Smooth seeking result',['p_smooth_result'],[],S('Done',banner('ok','New copy ready','Only the picture is new. Your original is unchanged.','okb'),card(row('video','Holiday Trip (smooth).mkv','3.1 GB · 0:31:10')+kv([('Jumps','At most 1 s apart (was 30 s)'),('Tracks','2 audio · 1 subtitle')])+'<small>Before</small>'+ticks(6)+'<small>After</small>'+ticks(40)),foot_p=bar(btn('Share','o','share'),btn('Play','f','play')),topb=top('Done','close')),['Summary table is cut off behind three stacked buttons.'])

flagempty = '<div class="empty">'+i('flag')+'<b>Which audio and subtitles play first</b><small>Changes MKV files in place, without copying them.</small>'+btn('Pick files','f','film')+btn('Pick a folder','n','folder')+'</div>'
add('dhome','Default tracks: start',['p_def_home'],['t_def_home'],S('Default tracks',flagempty,''),['Fine today. "Folder / Tree" is developer wording.','It changes the original file: say so clearly (it already does in small text).'])
def frow(n,a,s,st,c,on=True): return f'<div class="row boxed">{box(on)}<div class="rt"><b>{n}</b><div class="chips">{chip("Audio: "+a)}{chip("Subs: "+s)}</div></div>{chip(st,c)}</div>'
dl = h('3 files','Select all')+frow('Series E01.mkv','English','English','Will change','pri')+frow('Series E02.mkv','English','English','Will change','pri')+frow('Series E03.mkv','Japanese','Off','No change','mut')
ed = h('Series E01.mkv')+'<b class="pad">Audio that plays first</b>'+card(row(None,'Japanese · AAC','now the default',radio(False))+row(None,'English · AAC','',radio(True)),'list')+'<b class="pad">Subtitles</b>'+card(row(None,'Off','',radio(False))+row(None,'English · text','',radio(True))+row(None,'Always show (forced)','',sw(False)),'list')+btn('Use for similar files','n','check')
add('dlist','Default tracks: file list',['p_def_list'],[],(phone(top('Default tracks'),dl,bar(btn('Apply to 2 files'))), tablet(top('Default tracks'),dl,ed+btn('Apply to 2 files','f'))),['"1 files"; a long paragraph about "seed" tracks under the list.','"Apply to all similar" moves into the editor, where the choice is made.'])
add('deditor','Default tracks: editor',['p_def_editor'],[],S('Choose tracks',ed,'',foot_p=bar(btn('Cancel','o'),btn('Save choice','f'))),['Two audio tracks both badged DEFAULT; codec ids "A_AAC", "S_TEXT/UTF8".','On tablet the editor is the right pane of the list (shown above).'])
add('dres','Default tracks: results',['p_def_result'],[],S('Finished',banner('ok','2 files changed','1 needed no change','okb'),card(row('ok','Series E01.mkv','Audio English · subtitles English')+row('ok','Series E02.mkv','Audio English · subtitles English')+row('info','Series E03.mkv','Already right'),'list'),foot_p=bar(btn('Done','f')),topb=top('Finished','close')),['Only counts today; no file names, so a failure cannot be traced.'])

rh = card(row('film','Pick videos','One or several',ib('chev'))+row('folder','Pick a folder','Every video in it',ib('chev'))+row(None,'Include subfolders','',sw(False)),'list')
add('rhome','Rename: start',['p_ren_home'],['t_rename'],S('Rename videos','<p class="note">Removes site names, resolution and codec words from file names. You check every new name first.</p>'+rh,''),['Sits under "Beta" at the bottom of Settings. New: a Home tile.','Two big coloured blocks float mid-screen with no explanation.'])
def rr(new,old,tag='Will rename',c='pri',on=True): return f'<div class="row boxed">{box(on)}<div class="rt"><b>{new}</b><small class="{"" if old=="No change" else "old"}">{old}</small></div>{ib("edit")}</div>'
rlist = h('2 of 3 will change','Select all')+rr('One Movie (2021).mkv','One.Movie.2021.1080p.BluRay.x264.mkv')+rr('Two Movie (2022).mkv','Two.Movie.2022.720p.WEBRip.x265.mkv')+rr('Six Movie (2026).mkv','No change','No change','mut',False)
rules = card(''.join(row(None,t,'',sw(True)) for t in ['Site names at the start','Resolution (1080p, 4K…)','Video codec','Audio format','Source (BluRay, WEB…)','HDR words']),'list')
add('rprev','Rename: review',['p_ren_preview'],['t_land_rename'],(phone(top('Rename videos'),card(row('edit','Cleanup rules','12 of 12 on',ib('chev')),'list')+rlist,bar(btn('Cancel','o'),btn('Rename 2','f'))), tablet(top('Rename videos'),rlist,h('Rules · 12 on')+rules+'<div class="btns">'+btn('Cancel','o')+btn('Rename 2','f')+'</div>')),['Regex rules take a third of the phone screen above the files.','Two separate "Select All" controls.','New: rules collapse to one row (phone) or sit beside the list (tablet). Plain names, no regex.'])
add('rres','Rename: results',['p_ren_result'],[],S('Renamed',banner('ok','2 renamed','0 failed','okb'),card(row(None,'One Movie (2021).mkv','was One.Movie.2021.1080p.BluRay.x264.mkv')+row(None,'Two Movie (2022).mkv','was Two.Movie.2022.720p.WEBRip.x265.mkv'),'list'),foot_p=bar(btn('Done','f')),topb=top('Renamed','close')),['Good today; only tidier: new name first, old name in full below.'])

add('settings','Settings (main screen)',['p_settings','p_settings2'],['t_settings'],(A_settings(),T_settings()),['Jargon: "Safe Mode Copying", "Ignore Battery Optimizations" shown as a switch.','On tablet, rows stretch the full width: label and switch are far apart.','Rename (a tool) hides under Beta; update card has a large blank.'])
thm = dialog('Theme','<span class="opt">'+radio(True)+' Follow system</span><span class="opt">'+radio(False)+' Light</span><span class="opt">'+radio(False)+' Dark (black)</span>',[('Close','t')])
prev = card('<b>Try it</b>'+field('File name','www.example.site - Sample Film (2025) 1080p.mkv')+'<small>Becomes</small><b>Sample Film (2025).mkv</b>','tonal')
rl = card(''.join(row(None,t,ex,ib('edit')+sw(True)) for t,ex in [('Site names at the start','www.site.com - '),('Resolution','2160p, 1080p, 720p'),('Video codec','x264, HEVC, AV1'),('Audio format','AAC, DTS, Atmos'),('Source','BluRay, WEB-DL'),('HDR words','HDR10, DV')]),'list')
add('cleanup','Title cleanup rules',['p_cleanup'],['t_cleanup','t_land_cleanup'],S('Cleanup rules',prev,h('Rules','Reset')+rl+btn('Add your own','n','plus'),topb=top('Cleanup rules',trail=ib('more'))),['Raw regex is the main content; the built-in sample names a piracy site: use a neutral one.','The preview takes half the phone screen; on tablet the rail holds only "Back".','New: example words per rule, regex shown only when editing.'])
ad = dialog('Add a rule', field('Name','e.g. Remove my tag')+field('Text to remove','[MyTag]')+field('Replace with','(nothing)')+'<span class="opt">'+box(False)+' This is a regular expression (advanced)</span>',[('Cancel','t'),('Add','f')])
add('addrule','Add / edit rule dialog',['pd_addpattern'],[],(phone(top('Cleanup rules'),prev,overlay=ad), tablet(top('Cleanup rules'),prev,h('Rules')+rl,overlay=ad)),['Only regex is possible today.','NEW, optional: plain-text mode by default.'])
logs = card(''.join(f'<p class="log"><b>{t}</b> {m}</p>' for t,m in [('20:14:02','App started'),('20:14:02','Cache cleared, 2 files'),('20:15:40','Split started · 3 parts'),('20:18:21','Split done')]),'list')
files = card(row(None,'Today','527 bytes',ib('chev'))+row(None,'Yesterday','341 bytes',ib('chev')),'list')
add('logs','Diagnostic logs',['p_logs'],['t_logs'],(phone(top('Logs',trail=ib('share')+ib('more')),files+logs), tablet(top('Logs',trail=ib('share')+ib('more')),files,logs,ratio='1fr 2.4fr')),['Works. Only: short times instead of full ISO stamps in the viewer.'])
cd = dialog('Clear all logs?','Log files on this device are deleted. This cannot be undone.',[('Cancel','t'),('Clear','f')])
add('logclear','Clear logs / Reset rules dialogs',[],[],(phone(top('Logs'),logs,overlay=cd), tablet(top('Logs'),files,logs,overlay=cd,ratio='1fr 2.4fr')),['Standard confirm dialog; the same shape is used for Reset rules.'])
lic = card(''.join(row(None,n,l,ib('chev')) for n,l in [('FFmpegKit','LGPL-3.0 · opens in browser'),('dav1d','BSD-2-Clause'),('libass','ISC'),('FreeType','FTL'),('FriBidi','LGPL-2.1')]),'list')
add('oss','Open source licences',['p_oss'],['t_oss'],S('Licences','<p class="note">These libraries make the app possible. A tap opens the licence in your browser.</p>'+lic,''),['Rows leave the app for a browser without saying so.','On tablet, limit the column to 640 dp.'])
hl = card(''.join(row(n,t,s,ib('chev')) for n,t,s in [('cut','Split a video','4 steps'),('merge','Merge parts','3 steps'),('ff','Smooth seeking','What it changes'),('flag','Default tracks','3 steps'),('edit','Rename videos','3 steps')]),'list')
hr = card('<b>Split a video</b><ol><li>Tap Split and pick a video.</li><li>Choose how many parts, or a largest size.</li><li>Tap Start. You can leave the app.</li></ol>')
add('help','Help',['p_help'],['t_help'],S('How to use',hl,hr),['Screenshots inside Help are out of date (old name "MKV Slice", missing buttons).','New: short text steps, no pictures to keep current.'])
gone = dialog('Folder unavailable','"Split" can\'t be opened. The storage may be removed, or access was withdrawn.',[('Cancel','t'),('Pick another','f')])
add('gone','Folder unavailable / not enough space',[],['t_folder'],(phone(top('Split'),split_left,overlay=gone), T_split().replace('</div></div></div>','</div></div>'+gone+'</div>',1) if False else tablet(top('Split'),split_left,h('Preview')+preview,overlay=gone)),['Good today. Keep; name the folder.'])

# ---------------- page ----------------
def shots(names, kind):
    if not names:
        return f'<div class="none {kind}">No capture</div>'
    return ''.join(f'<figure><img loading="eager" src="shots/{n}.jpg" class="s-{kind}"><figcaption>{n[0:2].replace("p_","today, phone").replace("t_","today, tablet").replace("pd","today, dark")}</figcaption></figure>' for n in names)
def scaled(d, k): return f'<div class="fit" style="--k:{k}">{d}</div>'
def fig(d, cap, k): return f'<figure>{scaled(d,k)}<figcaption>{cap}</figcaption></figure>'

CSS = open(os.path.join(os.path.dirname(__file__),'style.css'),encoding='utf-8').read()

def compare(key,name,cur,curt,pair,why):
    ph,tb = pair
    return f'''<section class="screen" id="s-{key}"><h3>{name}</h3><ul>{"".join(f"<li>{w}</li>" for w in why)}</ul>
<div class="strip">{shots(cur,"p")}<div class="arrow">→</div>{fig(ph,"proposed, phone",.78)}</div>
<div class="strip">{shots(curt,"t") if curt else '<div class="none t">No tablet capture<br><small>no tablet layout or not captured</small></div>'}<div class="arrow">→</div>{fig(tb,"proposed, tablet",.56)}</div></section>'''

def direction(label, items):
    return f'<div class="dir"><h4>{label}</h4><div class="strip">{"".join(items)}</div></div>'

MAIN = [
 ('lib','Library (home)',['p_library','pd_library'],['t_library','t_land_library'],
   [fig(A_library(),'A · light',.72), fig(A_library(True),'A · dark',.72), fig(T_library(),'A · tablet',.56)],
   [fig(B_library(True),'B · dark',.72), fig(B_library(False),'B · light',.72), fig(T_B_library(True),'B · tablet',.56)]),
 ('split','Split setup',['p_split','pd_split'],['t_split'],
   [fig(A_split(),'A · light',.72), fig(A_split(True),'A · dark',.72), fig(T_split(),'A · tablet',.56)],
   [fig(B_split(True),'B · dark',.72), fig(B_split(False),'B · light',.72), fig(T_B_split(True),'B · tablet',.56)]),
 ('smooth','Smooth seeking',['p_smooth','pd_smooth'],[],
   [fig(A_smooth(),'A · light',.72), fig(A_smooth(True),'A · dark',.72), fig(T_smooth(),'A · tablet',.56)],
   [fig(B_smooth(True),'B · dark',.72), fig(B_smooth(False),'B · light',.72), fig(T_B_smooth(True),'B · tablet',.56)]),
 ('settings','Settings',['p_settings','pd_settings'],['t_settings'],
   [fig(A_settings(),'A · light',.72), fig(A_settings(True),'A · dark',.72), fig(T_settings(),'A · tablet',.56)],
   [fig(B_settings(True),'B · dark',.72), fig(B_settings(False),'B · light',.72), fig(T_B_settings(True),'B · tablet',.56)]),
]
def mainsec(key,name,cur,curt,a,b):
    return f'<section class="screen" id="m-{key}"><h3>{name}</h3><div class="strip">{shots(cur,"p")}{shots(curt,"t")}</div>{direction("A · Guided (recommended)",a)}{direction("B · Cutting room",b)}</section>'
def portraits():
    return '<section class="screen" id="portrait"><h3>A on a tablet held upright (as your Xiaomi Pad 6 was)</h3><p>Under about 840 dp wide the two panes share the width; under 600 dp the phone layout is used.</p><div class="strip">'+''.join(fig(x,c,.56) for x,c in [(T_library(portrait=True),'Home'),(T_split(portrait=True),'Split'),(T_smooth(portrait=True),'Smooth'),(T_settings(portrait=True),'Settings')])+'</div></section>'

def page(body, extra=''):
    return f'<!DOCTYPE html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Video Splitter redesign</title><style>{CSS}{extra}</style></head><body>{body}</body></html>'

intro = '''<header class="page"><h1>Video Splitter: redesign proposal</h1>
<p>Design only. No app code was changed. Pick a direction for the four main screens; every other screen is drawn in the recommended one, <b>A</b>.</p>
<div class="pick"><div><b>A · Guided (recommended)</b><br>Home is five big task tiles with a Jobs list under them; calm teal Material 3; one bottom action per screen; the same list + detail shape on tablet. Easiest to learn, smallest change to the code.</div>
<div><b>B · Cutting room</b><br>Home is the job queue with a "New" button and a running-job bar; video shown as a timeline; dark first, amber accent. Faster for heavy users, harder for first-timers, more work.</div></div>
<p>Today's pictures come from the CI walkthrough (run 51995725419, emulator), this tablet (Xiaomi Pad 6) and a local emulator (dark). All names in the designs are made up.</p>
<p><label><input type="checkbox" onchange="document.querySelectorAll('.screen .dev').forEach(d=>d.classList.toggle('flip',this.checked))"> Show all proposed screens in the opposite light/dark</label></p>
<nav class="toc">Main: ''' + ' '.join(f'<a href="#m-{m[0]}">{m[1]}</a>' for m in MAIN) + ' · All screens: ' + ' '.join(f'<a href="#s-{s[0]}">{s[1].split(" (")[0]}</a>' for s in SC) + '</nav></header>'

full = intro + '<h2>1. Main screens: two directions</h2>' + ''.join(mainsec(*m) for m in MAIN) + portraits() + '<h2>2. Every screen in direction A</h2>' + ''.join(compare(*s) for s in SC)
open(OUT+'index.html','w',encoding='utf-8').write(page(full))

# render pages (in the output folder so relative images work; deleted after rendering)
R = {}
for m in MAIN: R['main_'+m[0]] = mainsec(*m)
for k in ['failed','mergeorder','details','rprev','cleanup','dlist','jobs','progress']:
    R['screen_'+k] = compare(*[s for s in SC if s[0]==k][0])
R['portrait'] = portraits()
for k,v in R.items():
    open(OUT+f'_r_{k}.html','w',encoding='utf-8').write(page(v,'body{width:1560px;margin:0;padding:10px 24px}'))
print(len(SC), list(R))
