import os, re, glob
HERE = os.path.dirname(os.path.abspath(__file__))
src = open(os.path.join(HERE,'gen.py'),encoding='utf-8').read()
__file__ = os.path.join(HERE,'gen.py')
exec(src.split('# ---------------- page ----------------')[0])
OLD = {s[0]:s for s in SC}

# ---------------- wrappers ----------------
def A(title, main, side='', foot='', ov='', sh='', tb=None, rnav=0, lead='back', trail=''):
    t = tb if tb is not None else top(title, lead, trail)
    inl = foot.replace('class="bar"','class="bar inpane"')
    right = (h(sh) if sh else '') + side + inl if side else ''
    return (phone(t, main+side, foot, overlay=ov), tablet(t, main if side else main+inl, right, nav=rnav, overlay=ov))
def B(title, main, side='', foot='', ov='', sh='', tb=None, rnav=0, lead='back', trail='', fab='', dock='', ratio='1.3fr 1fr'):
    t = tb if tb is not None else top(title, lead, trail)
    inl = foot.replace('class="bar"','class="bar inpane"')
    right = (h(sh) if sh else '') + side + inl if side else ''
    return (phone(t, main+side, dock+foot, dark=True, cls='B', overlay=ov+fab),
            tablet(t, main if side else main+inl, right, foot=dock, nav=rnav, dark=True, cls='B', overlay=ov, ratio=ratio))
def bsheet(title, text, btns): return sheet(f'<b class="bt">{title}</b><p class="note">{text}</p>' + ''.join(btn(t,k) for t,k in btns))
def day(t): return f'<div class="day">{t}</div>'
def big(*cells): return '<div class="stats">' + ''.join(f'<div><b>{a}</b><small>{b}</small></div>' for a,b in cells) + '</div>'
def hero(cells, extra=''): return card((big(*cells) if cells else '')+extra,'tonal')
def seqs(states, labels=None): return '<div class="tl seq">' + ''.join(f'<span class="{s}">{(labels[k] if labels else k+1)}</span>' for k,s in enumerate(states)) + '</div>'
def lst(*rows): return card(''.join(rows),'list')
def busy(title, sub, pct=None):
    return f'<div class="empty"><div class="ring" style="--p:{pct if pct is not None else 25}"><div><b>{str(pct)+"%" if pct is not None else "…"}</b></div></div><b>{title}</b><small>{sub}</small></div>'
def empty(icon,title,sub,*b): return '<div class="empty">'+i(icon)+f'<b>{title}</b><small>{sub}</small>'+''.join(b)+'</div>'
def menu(items): return '<div class="menu">' + ''.join(f'<span>{t}</span>' for t in items) + '</div>'
def toast(t): return f'<div class="toast">{t}</div>'
def over(pair, ov): return tuple(d[:-6]+ov+'</div>' for d in pair)

# ---------------- shared B bits ----------------
bdock = B_dock()
bhead_movie = hero([('2:11:04','14.2 GB'),('3','parts'),('4.7 GB','each')], timeline([('1',1),('2',1),('3',1)],'big'))
bsettings_main = bset.split('<div class="day">More</div>')[0]
bsettings_more = '<div class="day">More</div>'+bset.split('<div class="day">More</div>')[1]
def B_home(ov=''): return over((B_library(True), T_B_library(True)), ov)
def A_home(ov=''): return over((A_library(), T_library()), ov)

ITEMS = []
def N(key, group, name, srcf, a, b, cur=(), curt=(), none='No capture', why=()):
    ITEMS.append(dict(key=key,group=group,name=name,src=srcf,a=a,b=b,cur=list(cur),curt=list(curt),none=none,why=list(why)))
def O(key, group, srcf, b, name=None, a=None, cur=None, curt=None, none='No capture', why=None):
    s = OLD[key]
    N(key, group, name or s[1], srcf, a or s[4], b, s[2] if cur is None else cur, s[3] if curt is None else curt, none, s[5] if why is None else why)
NOT = 'Not shown in the app today'

# ===== Start and Home =====
g='Start and Home'
N('onboarding',g,'Onboarding (route exists, nothing opens it)','route onboarding · OnboardingScreen.kt',
  A('', empty('film','Video Splitter','Split large videos without re-encoding, keeping all audio and subtitles. Merge them back anytime.',btn('Get started','f'),btn('Not now','t')), tb=top('',None)),
  B('', hero([('5','tools')], seqs(['done']*5,['Split','Merge','Smooth','Tracks','Names']))+'<p class="note">Cut, join and tidy videos on this device. Nothing leaves it.</p>', foot=bar(btn('Choose where to save','f','folder')), tb=top('Video Splitter',None)),
  none=NOT, why=['Dead code today. Recommendation: delete it; the first-run dialog does the job.'])
O('first',g,'FirstRunDialog (MainActivity.kt)', B_home(sheet('<b class="bt">Where should new videos go?</b><p class="note">Split, merged and smoothed videos are saved there. Change it any time in Settings.</p>'+btn('Choose a folder','f','folder')+btn('Later','t'))))
N('library',g,'Home with jobs','route library · LibraryScreen / LibraryScreenTablet', A_home(), B_home(), ['p_library','pd_library'], ['t_library'],
  why=['Four stacked buttons cover rows.','A: task tiles first. B: the queue is the home screen.'])
O('empty',g,'route library (no jobs)', B('Jobs', bfilter+empty('cut','Nothing cut yet','Your jobs line up here. Originals are never changed by Split, Merge or Smooth.'), tb=top('Jobs',None,ib('gear')), fab=bfab))
def jd(name,sub,state,cls,*rest): return sheet(row('cut',name,sub,chip(state,cls))+''.join(rest))
N('jobfail',g,'Job details: failed (Retry)','JobDetailSheet.kt',
  A_home(jd('City Walk','Split · Failed at 19:39','Failed','err',banner('warn',"A file can't be opened",'It may have been moved or deleted.','err'),'<span class="link">Show technical details</span>',btn('Retry','f','retry'),btn('Delete from list','t','del'))),
  B_home(sheet('<b class="bt">City Walk</b>'+seqs(['bad','todo','todo'])+banner('warn',"A file can't be opened",'Moved or deleted? Put it back, then retry.','err')+'<span class="link">Technical details</span><div class="btns">'+btn('Remove','o','del')+btn('Retry','f','retry')+'</div>')),
  ['p_failed'], ['t_failed_sheet'], why=['"Delete row" → "Delete from list": it never deletes files.'])
O('failed',g,'JobDetailSheet.kt (resume)', B_home(sheet('<b class="bt">Nature Series S01E02</b><p class="note">Stopped: the app was closed. 2 of 4 parts are finished.</p>'+seqs(['done','done','todo','todo'])+btn('Resume the last 2 parts','f','play')+'<div class="btns">'+btn('Start over','o')+btn('Remove','t','del')+'</div>')), name='Job details: resume a split')
N('jobcancel',g,'Job details: cancelled or finished track job','JobDetailSheet.kt',
  A_home(jd('12 files in "Series"','Default tracks · Finished at 18:40','Done','ok',card(kv([('Changed','11'),('Already right','1'),('Failed','0')])),btn('Delete from list','t','del'))),
  B_home(sheet('<b class="bt">12 files in "Series"</b><p class="note">Default tracks · finished 18:40</p>'+big(('11','changed'),('1','already right'),('0','failed'))+btn('Remove from list','o','del'))),
  why=['Cancelled jobs use the same sheet with Retry.'])
O('jobs',g,'optional new screen (S14 spec)', B('Jobs', bfilter+blist+day('Last week')+brow('cut','Lecture 04','Split 3 · 2.2 GB','Done','ok'), h('Selected')+card(kv([('City Walk','Merge of 3'),('Size','5.2 GB'),('Finished','Yesterday 21:10')]))+btn('Clear finished jobs','o','del'), tb=top('Jobs',None,ib('more')), rnav=1), name='Jobs: history and filters (OPTIONAL, not built)', cur=[], curt=[], none=NOT)
N('interrupted',g,'Interrupted change: roll back?','AlertDialog · LibraryShared.kt',
  A_home(dialog('A change was interrupted','"Series E01.mkv" was being changed when the app closed. Put it back the way it was?',[('Not now','t'),('Put it back','f')])),
  B_home(bsheet('Series E01.mkv was half changed','The app closed while setting default tracks. Restoring takes a second and keeps every track.',[('Restore the file','f'),('Ignore','t')])),
  why=['"Rollback" is developer wording.','"Dismiss" should say what stays: the file as it is.'])
O('gone',g,'FolderValidationDialog.kt (not reachable / access withdrawn / not writable)', B('Split', bhead_movie+bpre, ov=bsheet("Can't save to Movies / Split",'The storage was removed or access was withdrawn.',[('Choose another folder','f'),('Cancel','t')])), name='Folder problem dialog: unavailable')
N('space',g,'Folder problem dialog: not enough space','FolderValidationDialog.kt',
  A('Split', split_left, ov=dialog('Not enough space','This needs 14.2 GB and the folder has 9.8 GB free.',[('Cancel','t'),('Pick another folder','f')])),
  B('Split', bhead_movie, ov=sheet('<b class="bt">4.4 GB short</b>'+prog(100)+'<p class="note">Needs 14.2 GB · 9.8 GB free in Movies / Split</p>'+btn('Choose another folder','f','folder')+btn('Cancel','t'))))
ntf = lambda extra: '<div class="shade">'+card(row('cut','Splitting Video','Sample Movie One · part 2 of 3')+extra)+'</div>'
N('notif',g,'Job notification','JobService.buildNotification (system shade)',
  A('', ntf(prog(60)+'<div class="btns">'+btn('Cancel','t')+'</div>'), tb=top('Notifications',None)),
  B('', ntf(prog(60)+'<small>2/3 parts · 4 min left · 118 MB/s</small><div class="btns">'+btn('Cancel','t')+'</div>'), tb=top('Notifications',None)),
  why=['Android draws the frame; only title, text, progress and actions are ours.'])
N('toasts',g,'Short messages (toasts and snackbars)','Toast / Snackbar: VideoIntents, LibraryShared, DefaultTracks, Cleanup, Progress',
  A('Video Splitter', lib_body, ov=toast('No app on this device can play this video'), tb=top('Video Splitter',None)),
  B('Jobs', blist, ov=toast('No app can play this video · <u>Share instead</u>'), tb=top('Jobs',None)),
  why=['Raw exception text ("Export failed: …") should say what to do.'])

# ===== Split =====
g='Split'
O('details',g,'route file_details', B('Video', hero([('2:11:04','length'),('14.2 GB','size'),('1080p','HEVC')])+day('Audio')+lst(row(None,'English','AAC 5.1',chip('Default','pri')),row(None,'Japanese','AAC stereo')), day('Subtitles')+lst(row(None,'English','SRT'),row(None,'Hindi','SRT'),row(None,'English SDH','PGS picture')), foot=bar(btn('Cut this video','f','cut'))))
N('detload',g,'File details: reading the file','FileDetailsScreen.kt (loading)',
  A('Video details', busy('Reading the video…','Large files take a few seconds.')),
  B('Video', '<div class="skel"></div><div class="skel s"></div><div class="skel"></div><p class="note center">Reading Sample Movie One…</p>'))
N('deterr',g,'File details: cannot read','FileDetailsScreen.kt (error)',
  A('Video details', empty('warn',"This video can't be read",'The file may be damaged or still copying.',btn('Try again','f','retry'),btn('Pick another video','t'))),
  B('Video', card(seqs(['bad'],["can't be read"]))+'<p class="note">Damaged or still copying?</p>', foot=bar(btn('Pick another','o'),btn('Try again','f','retry'))))
O('split',g,'route split_config', (B_split(True), T_B_split(True)), name='Split setup')
O('byte',g,'SplitConfigScreen (byte-exact)', (B_byte('number'), T_B_byte('number')), a=(A_byte('number'),T_byte('number')))
ITEMS[-1]['states'] = [('By number of parts', ITEMS[-1]['a'], ITEMS[-1]['b']), ('By size per part (MB or GB)', (A_byte('size'),T_byte('size')), (B_byte('size'),T_B_byte('size')))]
N('spliterr',g,'Split setup: missing or wrong input','SizeField.kt, SplitConfigViewModel (Continue disabled)',
  A('Split', filecard+exactsw(True)+howto('size')+'<div class="bad">'+sizerow('0.')+'<small>Enter a size above 0.</small></div>'+row('folder','Save to','No folder chosen','<span class="link">Choose</span>','boxed'), foot=bar(btn('Start split','d'),note='Enter a size and choose a folder')),
  B('Split', hero([('2:11:04','14.2 GB'),('?','parts')], seqs(['todo'],['enter a size']))+bexact(True)+bhow('size')+'<div class="bad">'+sizerow('0.')+'<small>Enter a size above 0.</small></div>'+lst(row('folder','No folder chosen','Tap to choose',ib('chev'))), foot=bar(btn('Cut','d'))),
  why=['Say why the button is off.'])
O('tracks',g,'TrackPicker.kt', B('Split', bhead_movie, ov=sheet('<b class="bt">Keep 3 of 4 tracks</b><div class="day">Audio</div><div class="chips">'+chip('✓ English 5.1','sel')+chip('✓ Japanese','sel')+'</div><div class="day">Subtitles</div><div class="chips">'+chip('English')+chip('✓ Hindi','sel')+'</div>'+btn('Done','f'))), why=OLD['tracks'][5]+['Normal split only. An exact byte copy has no track choice.'])
O('confirm',g,'route split_confirm', B('Split', bhead_movie+bpre, ov=sheet('<b class="bt">Cut into 3?</b>'+kv([('Into','Movies / Split'),('Tracks','All 5'),('About','3 min')])+btn('Hold to start','f','cut')+btn('Back','t'))), why=['A whole screen repeats the form today.','B: press-and-hold replaces the confirm screen.'])
def rvb(): return sheet('<b>Ready to split</b>'+kv([('Method','Exact byte copy'),('Parts','4, at most 4 GB'),('Save to','Movies / Split / Sample Movie One'),('Time','≈ 2 min')])+'<small>The parts will not play until they are merged.</small><div class="btns">'+btn('Back','o')+btn('Start','f','cut')+'</div>')
def brvb(): return sheet('<b class="bt">Cut into 4 exact parts?</b>'+kv([('Largest','4 GB'),('Into','Movies / Split')])+'<p class="note">The parts will not play until they are merged.</p>'+btn('Hold to start','f','cut')+btn('Back','t'))
ITEMS[-1]['states'] = [('Normal split', ITEMS[-1]['a'], ITEMS[-1]['b']),
  ('Exact byte copy (no tracks line)', (phone(top('Split'),byte_left('size'),bar(btn('Start split · 4 parts')),overlay=rvb()), tablet(top('Split'),byte_left('size'),h('Preview')+byte_preview('size'),overlay=rvb())),
   (phone(top('Split'),bbyte_main('size'),dark=True,cls='B',overlay=brvb()), tablet(top('Split'),bbyte_main('size'),h('Source and output')+bopts(False),dark=True,cls='B',overlay=brvb())))]
def bfile(n,info,k): return card(row('video',n,info,ib('close'))+timeline([(str(x+1),1) for x in range(k)]))
O('several',g,'route split_many', B('Split 2 videos', bfile('Sample Movie One','14.2 GB · 3 parts',3)+bfile('Holiday Trip','3.0 GB · 3 parts',3), day('For all')+bpre.replace(h('Presets'),'')+lst(row('folder','Movies / Split','212 GB free',ib('chev'))), foot=bar(btn('Cut 2 videos','f','cut'))), why=OLD['several'][5]+['There is no exact byte copy for several videos, today or in the mock-ups.'])
N('severalspace',g,'Split several: not enough space','AlertDialog · SplitManyScreen.kt',
  A('Split 2 videos', sv, ov=dialog('Not enough space','All the parts need about 17.2 GB and the folder has 12 GB free.',[('Cancel','t'),('Start anyway','o')])),
  B('Split 2 videos', bfile('Sample Movie One','14.2 GB',3)+bfile('Holiday Trip','3.0 GB',3), ov=sheet('<b class="bt">Room for the first only</b>'+seqs(['done','bad'],['14.2 GB fits','3.0 GB does not'])+'<p class="note">17.2 GB needed · 12 GB free</p>'+btn('Cut the first one','f')+btn('Start both anyway','o')+btn('Cancel','t'))),
  why=['"Cut the first one" is a new, optional action.'])
cp = ''.join(f'<div class="row boxed"><div class="rt"><small class="old">www.example.site - Sample Film 1080p.part{k}.mkv</small><b>Sample Film.part{k}.mkv</b></div></div>' for k in (1,2,3))
N('cleanprev',g,'Title cleanup preview sheet (in code, never shown)','ModalBottomSheet · CleanupPreviewSheet.kt',
  A('Split', split_left, ov=sheet('<b>Names after cleanup</b>'+cp+'<small>Only file names change.</small><div class="btns">'+btn('Keep original','o')+btn('Use new names','f')+'</div>')),
  B('Split', bhead_movie, ov=sheet('<b class="bt">New names</b><p class="note"><s>www.example.site - </s>Sample Film<s> 1080p</s>.part1…3.mkv</p>'+seqs(['done']*3,['part1','part2','part3'])+btn('Use new names','f')+btn('Keep original','t'))),
  none=NOT, why=['Delete it, or wire it up (owner decides).'])
N('collision',g,'Folder already has files (in code, never shown)','ModalBottomSheet · FolderCollisionSheet.kt',
  A('Split', split_left, ov=sheet('<b>Folder already has files</b><small>Movies / Split / Sample Movie One</small>'+btn('Save in a new folder','f','folder')+btn('Replace matching files','o')+btn('Cancel','t'))),
  B('Split', bhead_movie, ov=sheet('<b class="bt">Sample Movie One exists</b>'+lst(row('folder','New folder "Sample Movie One (2)"','Nothing is touched',radio(True)),row('warn','Replace matching files','Old parts are lost',radio(False)))+btn('Continue','f')+btn('Cancel','t'))),
  none=NOT, why=['Today the app gives new parts a free name instead, so this may not be needed.'])
N('promote',g,'Picture subtitles notice (in code, never shown)','ModalBottomSheet · ContainerPromotionSheet.kt',
  A('Split', split_left, ov=sheet(banner('info','Some subtitles are pictures','A few TVs cannot show them.','warn')+btn('Keep them as they are','f')+btn('Cancel','t'))),
  B('Split', bhead_movie, ov=sheet('<b class="bt">Picture subtitles</b><p class="note">PGS tracks are copied as they are; some TVs cannot show them.</p>'+lst(row('flag','English SDH','PGS',sw(True)))+btn('Continue','f')+btn('Cancel','t'))),
  none=NOT, why=['The sheet offers to turn picture subtitles into text. That needs text recognition the app does not have, so the offer is left out. Recommendation: delete the sheet.'])

# ===== Progress and results =====
g='Progress and results'
O('progress',g,'route job_progress', B('Splitting', hero([('60%','done'),('4 min','left'),('118','MB/s')], seqs(['done','now','todo'])), lst(row('ok','Part 1','0:00 – 0:43 · 4.7 GB'),row('cut','Part 2','writing · 62%'),row('film','Part 3','waiting')), foot=bar(btn('Cancel job','o','close')), lead='close'), name='Progress: running')
N('analyze',g,'Progress: reading keyframes','JobProgressScreen.kt (analyzing)',
  A('Splitting', busy('Finding where to cut…','This takes a few minutes for a large file.'), foot=bar(btn('Cancel job','o','close')), lead='close'),
  B('Splitting', hero([('…','reading'),('14.2 GB','file')], ticks(30))+'<p class="note">Looking for keyframes. Cuts can only happen there.</p>', foot=bar(btn('Cancel job','o','close')), lead='close'))
O('waiting',g,'JobProgressScreen.kt (queued)', B('Waiting', hero([('2nd','in line'),('3','parts')], seqs(['todo']*3))+day('Ahead of it')+card(row('cut','Sample Movie One','Splitting · 60%')+prog(60)), foot=bar(btn('Remove from queue','o','close')), lead='close'))
N('progfail',g,'Progress: failed or cancelled','JobProgressScreen.kt (Go Back)',
  A('Split failed', empty('warn','The split stopped','Not enough space after part 1. Part 1 is kept.'), foot=bar(btn('Back','o'),btn('Resume','f','play')), lead='close'),
  B('Stopped', hero([('1 of 3','parts kept')], seqs(['done','bad','todo']))+banner('warn','Ran out of space','Free 9 GB, then resume.','err'), foot=bar(btn('Back','o'),btn('Resume','f','play')), lead='close'),
  why=['Today only "Execution Failed" and "Go Back".','Resume here is new on this screen (it exists in job details).'])
bparts = lst(row('film','Part 1','0:00 – 0:43 · 4.7 GB',ib('share')),row('film','Part 2','0:43 – 1:27 · 4.8 GB',ib('share')),row('film','Part 3','1:27 – 2:11 · 4.7 GB',ib('share')))
O('splitres',g,'route split_result', B('Done', hero([('3','parts'),('14.2 GB','total'),('2:41','taken')], seqs(['done']*3)), bparts, foot=bar(btn('Folder','o','folder'),btn('Merge back','f','merge')), lead='close'), name='Split result')
def reserr(t): return (A(t, empty('warn',"Can't show this result",'The files may have been moved, renamed or deleted.',btn('Back to Home','f','home')), lead='close'),
                    B(t, card(seqs(['bad'],['files not found']))+'<p class="note">Moved, renamed or deleted since the job ran.</p>', foot=bar(btn('Remove from list','o','del'),btn('Home','f','home')), lead='close'))
a,b = reserr('Split result'); N('splitreserr',g,'Split result: files missing','SplitResultScreen.kt (error)',a,b)
O('mergeres',g,'route merge_result', B('Merged', hero([('45:36','length'),('2.1 GB','size'),('1 s','taken')], seqs(['done']*3,['part1','part2','part3'])), lst(row(None,'My Show S01E01.mkv','Movies / Merged'),row(None,'Tracks kept','2 audio · 2 subtitle')), foot=bar(btn('Share','o','share'),btn('Play','f','play')), lead='close'), name='Merge result')
O('smoothres',g,'route merge_result (smooth)', B('Done', hero([('1 s','between jumps'),('30 s','before')], ticks(40))+lst(row('video','Holiday Trip (smooth).mkv','3.1 GB · 0:31:10')), foot=bar(btn('Share','o','share'),btn('Play','f','play')), lead='close'))
a,b = reserr('Result'); N('mergereserr',g,'Merge / smooth result: file missing','MergeResultScreen.kt (error)',a,b)

# ===== Merge =====
g='Merge'
def bpart(k): return brow('merge',f'part00{k}',['565 MB · 12:04','702 MB · 15:10','850 MB · 18:22'][k-1],'≡','ok')
bml = bpart(1)+bpart(2)+bpart(3)
bmsum = hero([('3','parts'),('45:36','length'),('2.1 GB','size')], timeline([('1',12),('2',15),('3',18)],'big'))
O('mergeempty',g,'route merge_order (empty)', B('Merge', hero([('0','parts')], seqs(['todo']*3,['+','+','+']))+'<p class="note center">Pick all the parts at once. They sort by number.</p>', foot=bar(btn('Pick parts','f','plus'))))
O('mergeorder',g,'route merge_order', B('Merge', bmsum+day('Drag to reorder')+bml, foot=bar(btn('Add','o','plus'),btn('Next','f','chev'))), name='Merge: order parts', cur=['p_merge_order'])
N('mergebyte',g,'Merge: exact-byte parts','MergeOrderScreen.kt (Byte Merge Mode)',
  A('Merge parts', banner('ok','Exact-byte parts','All 3 are here and belong together.','okb')+mrow(1,'My Show · <mark>1 of 3</mark>','1 MB')+mrow(2,'My Show · <mark>2 of 3</mark>','1 MB')+mrow(3,'My Show · <mark>3 of 3</mark>','50 KB'), foot=bar(btn('Next','f','chev'))),
  B('Merge', hero([('3 of 3','present'),('exact','copy')], seqs(['done']*3))+brow('merge','part 1 of 3','1 MB','✓','ok')+brow('merge','part 2 of 3','1 MB','✓','ok')+brow('merge','part 3 of 3','50 KB','✓','ok'), foot=bar(btn('Next','f','chev'))),
  ['p_merge_byte'], why=['The parts fix their own order: no drag handles, no "0m 0s".'])
N('mergecheck',g,'Merge: checking the parts','MergeOrderScreen.kt ("Verifying parts…")',
  A('Merge parts', ml+'<div class="center"><small>Checking the parts…</small></div>'+prog(40), foot=bar(btn('Next','d'))),
  B('Merge', hero([('2 of 3','checked')], seqs(['done','done','now']))+bml, foot=bar(btn('Checking…','d'))))
N('mergebad',g,'Merge: parts do not match or are missing','MergeOrderScreen.kt (warning cards)',
  A('Merge parts', banner('warn','One part does not match','It has a different codec. Remove it to continue.','err')+mrow(1,'…S01E01 · <mark>part001</mark>','565 MB')+'<div class="badrow">'+mrow(2,'Other video.mkv','H.264; the others are HEVC')+'</div>'+mrow(3,'…S01E01 · <mark>part003</mark>','850 MB'), foot=bar(btn('Next','d'))),
  B('Merge', hero([('1','does not fit')], seqs(['done','bad','done']))+bpart(1)+brow('merge','Other video.mkv','H.264, the others are HEVC','Remove','err')+bpart(3), foot=bar(btn('Next','d'))))
O('mergecfg',g,'route merge_config', B('Merge', bmsum, field('Name','My Show S01E01')+lst(row('folder','Movies / Merged','212 GB free',ib('chev'))), foot=bar(btn('Join 3 parts','f','merge'))), name='Merge: name and folder')

# ===== Smooth seeking =====
g='Smooth seeking'
O('smooth',g,'route smooth_seeking', (B_smooth(True), T_B_smooth(True)), name='Smooth seeking: videos chosen', cur=['p_smooth','pd_smooth'])
N('smoothempty',g,'Smooth seeking: nothing picked','SmoothScreen.kt (no videos)',
  A('Smooth seeking', why+pick+empty('ff','Pick videos that are slow to jump in','Each one is checked first.'), foot=bar(btn('Start','d'))),
  B('Smooth seeking', card('<small>A slow video</small>'+ticks(5)+'<small>After</small>'+ticks(40))+'<p class="note">Each mark is a place a player can jump to.</p>', foot=bar(btn('Add folder','o','folder'),btn('Add videos','f','plus'))),
  ['p_smooth_empty','pd_smooth_empty'], why=['Smooth seeking on a tablet was never captured; the code uses the phone layout.'])
N('smoothlook',g,'Smooth seeking: looking at videos','SmoothScreen.kt (scanning / looking)',
  A('Smooth seeking', why+pick+vid(True,'Holiday Trip.mkv','Jumps up to 30 s apart · 3.0 GB','Needs it','warnc')+row(None,'City Walk.mp4','Looking at the video…',chip('…'),'boxed'), foot=bar(btn('Looking… 1 of 4','d'))),
  B('Smooth seeking', ruler('Holiday Trip.mkv','3.0 GB · jumps 30 s apart',5)+card('<b>City Walk.mp4</b><small>Looking…</small><div class="skel s"></div>'), foot=bar(btn('1 of 4 checked','d'))))
N('smoothwarn',g,'Smooth seeking: before you start','AlertDialog · SmoothScreen.kt',
  A('Smooth seeking', vids, ov=dialog('Before you start','The battery is at 18% and not charging. The folder may run out of space.',[('Cancel','t'),('Start anyway','f')])),
  B('Smooth seeking', ruler('Holiday Trip.mkv','3.0 GB',5), ov=sheet('<b class="bt">Plug in first?</b>'+big(('18%','battery'),('42 min','needed'))+btn('Start anyway','o')+btn('Wait','f'))))

# ===== Default tracks =====
g='Default tracks'
O('dhome',g,'route default_tracks_flow (idle)', B('Default tracks', hero([('MKV','in place'),('0','bytes copied')])+'<p class="note">Choose which audio and subtitles play first.</p>'+lst(row('film','Pick files','One or several',ib('chev')),row('folder','Pick a folder','All MKV files inside',ib('chev')))), name='Default tracks: start')
N('dscan',g,'Default tracks: scanning folder','DefaultTracksFlowScreen.kt ScanningContent',
  A('Default tracks', busy('Looking in the folder…','34 files found'), foot=bar(btn('Cancel','o'))),
  B('Default tracks', hero([('34','found')], ticks(34))+'<div class="skel"></div><div class="skel"></div>', foot=bar(btn('Stop','o'))))
N('danalyze',g,'Default tracks: reading tracks','DefaultTracksFlowScreen.kt AnalyzingContent',
  A('Default tracks', busy('Reading tracks…','12 of 34 files',35), foot=bar(btn('Cancel','o'))),
  B('Default tracks', hero([('12 / 34','read')], prog(35))+brow('flag','Series E01.mkv','2 audio · 1 subtitle','✓','ok')+brow('flag','Series E02.mkv','2 audio · 1 subtitle','✓','ok'), foot=bar(btn('Stop','o'))))
bdl = brow('flag','Series E01.mkv','Audio EN · Subs EN','Change','ok')+brow('flag','Series E02.mkv','Audio EN · Subs EN','Change','ok')+brow('flag','Series E03.mkv','Audio JA · Subs off','Same','ok')
bed = day('Audio first')+'<div class="chips">'+chip('Japanese')+chip('✓ English','sel')+'</div>'+day('Subtitles')+'<div class="chips">'+chip('Off')+chip('✓ English','sel')+'</div>'+lst(row(None,'Always show (forced)','',sw(False)))
O('dlist',g,'DefaultTracksFlowScreen.kt ReadyList', B('Default tracks', day('Set for all 3')+bed, day('Files')+bdl, foot=bar(btn('Apply to 2 files','f','check'))), why=OLD['dlist'][5]+['B: choose once for all files; tap a file to differ.'])
O('deditor',g,'TrackEditorScreen', B('Series E01.mkv', day('Audio first')+lst(row(None,'Japanese','AAC · default now',radio(False)),row(None,'English','AAC',radio(True))), day('Subtitles')+lst(row(None,'Off','',radio(False)),row(None,'English','text',radio(True)),row(None,'Always show','',sw(False))), foot=bar(btn('Cancel','o'),btn('Save','f'))), name='Default tracks: one file')
N('dapply',g,'Default tracks: applying','ApplyingContent',
  A('Applying changes', '<b class="pad">1 of 2 · 50%</b>'+prog(50)+lst(row('ok','Series E01.mkv','Updated'),row('flag','Series E02.mkv','Changing…',prog(40))), foot=bar(btn('Cancel','o'))),
  B('Applying', hero([('1 / 2','files')], seqs(['done','now']))+brow('flag','Series E01.mkv','Updated','✓','ok')+brow('flag','Series E02.mkv','Changing…','40%','ok'), foot=bar(btn('Stop after this file','o'))),
  why=['"Stop after this file" (B) says what Cancel does.'])
O('dres',g,'ResultsContent', B('Finished', hero([('2','changed'),('1','same'),('0','failed')], seqs(['done','done','todo'],['E01','E02','E03'])), bdl, foot=bar(btn('Done','f')), lead='close'), name='Default tracks: results')

# ===== Rename =====
g='Rename'
O('rhome',g,'route rename_videos', B('Rename', card('<small>Before</small><b class="old">Sample.Film.2025.1080p.WEB-DL.mkv</b><small>After</small><b>Sample Film (2025).mkv</b>','tonal')+lst(row('film','Pick videos','',ib('chev')),row('folder','Pick a folder','',ib('chev')),row(None,'Include subfolders','',sw(False)))), name='Rename: pick files or a folder', why=OLD['rhome'][5]+['The folder picker itself is Android\'s and is not redesigned.'])
N('rscan',g,'Rename: scanning the folder','RenameVideosScreen.kt (Scanning)',
  A('Rename videos', busy('Looking for videos…','128 found'), foot=bar(btn('Cancel','o'))), B('Rename', hero([('128','found')], ticks(40))+'<div class="skel"></div><div class="skel"></div><div class="skel"></div>', foot=bar(btn('Stop','o'))),
  why=['A Cancel button during the scan is new.'])
N('rnone',g,'Rename: no videos found','RenameVideosScreen.kt (ReadyList, empty)',
  A('Rename videos', empty('film','No videos in this folder','Try another folder, or include subfolders.',btn('Pick another folder','f','folder'),btn('Include subfolders','n'))),
  B('Rename', hero([('0','videos')])+lst(row(None,'Include subfolders','Scan again with them',sw(False))), foot=bar(btn('Pick another folder','f','folder'))),
  why=['Today an empty list with "Rename (0)" and no explanation (read from code).'])
def brn(new,old,state='Rename',cls='ok'): return brow('edit',new,old,state,cls)
brl = brn('One Movie (2021).mkv','One.Movie.2021.1080p.BluRay.x264.mkv')+brn('Two Movie (2022).mkv','Two.Movie.2022.720p.WEBRip.x265.mkv')+brn('Six Movie (2026).mkv','already clean','Skip')
brules = '<div class="chips">'+''.join(chip('✓ '+t,'sel') for t in ['Site names','Resolution','Codec','Audio','Source','HDR'])+chip('+ Rule')+'</div>'
O('rprev',g,'RenameVideosScreen / Tablet (ReadyList)', B('Rename', brules+hero([('2','will change'),('1','stays')])+brl, foot=bar(btn('Cancel','o'),btn('Rename 2','f'))), name='Rename: preview list', cur=['p_ren_preview'], curt=[], why=['Rules take a third of the screen today.','B: rules are on/off chips.'])
def st(n,old,tag,c): return f'<div class="row boxed">{box(c=="pri")}<div class="rt"><b>{n}</b><small>{old}</small></div>{chip(tag,c)}{ib("edit")}</div>'
N('rstatus',g,'Rename: name taken, invalid or locked','RenameVideosScreen.kt status pills (COLLISION, INVALID, UNRENAMABLE, UNVERIFIABLE)',
  A('Rename videos', h('1 of 4 will change')+st('One Movie (2021) (1).mkv','Name was taken: a number is added','Will rename','pri')+st('Two Movie (2022).mkv','A file with this name is already there','Name taken','err')+st('.mkv','Nothing is left after cleanup','Invalid name','err')+st('Cloud clip.mp4','This storage does not allow renaming','Locked','mut'), foot=bar(btn('Cancel','o'),btn('Rename 1','f'))),
  B('Rename', hero([('1','will change'),('3','need a look')], seqs(['done','bad','bad','todo']))+brn('One Movie (2021) (1).mkv','number added')+brn('Two Movie (2022).mkv','name already taken','Fix','err')+brn('.mkv','nothing left after cleanup','Fix','err')+brn('Cloud clip.mp4','storage does not allow it','Locked'), foot=bar(btn('Cancel','o'),btn('Rename 1','f'))),
  why=['One-word labels like "UNVERIFIABLE" become a sentence saying why.'])
ed = dialog('Edit name','<small>Was: One.Movie.2021.1080p.mkv</small>'+field('New name','One Movie (2021)','.mkv')+'<span class="opt">'+box(True)+' Add a number if the name exists</span>',[('Cancel','t'),('Save','f')])
N('redit',g,'Rename: edit one file','AlertDialog EditRowDialog · RenameVideosScreen.kt',
  A('Rename videos', rlist, ov=ed),
  B('Rename', brl, ov=sheet('<small class="old">One.Movie.2021.1080p.BluRay.x264.mkv</small>'+field('New name','One Movie (2021)','.mkv')+'<div class="chips">'+chip('(2021)','sel')+chip('1080p')+chip('BluRay')+'</div>'+lst(row(None,'Add a number if taken','',sw(True)))+btn('Save','f'))),
  why=['Today the only button says "Close".','B\'s word chips are a new, optional idea.'])
addr = field('Text to remove','[MyTag]')+field('Label (optional)','My tag')+field('Replace with','(nothing)')
N('raddrule',g,'Rename: add a rule from the preview','RenameVideosScreen.kt (inline "New Cleanup Rule")',
  A('Rename videos', rlist, ov=sheet('<b>New rule</b>'+addr+'<div class="btns">'+btn('Cancel','t')+btn('Add rule','f')+'</div>')),
  B('Rename', brules+brl, ov=sheet('<b class="bt">Remove a word</b>'+field('Text','[MyTag]')+'<p class="note"><s>[MyTag] </s>Sample Film.mkv · 4 files match</p>'+lst(row(None,'Regular expression','',sw(False)))+btn('Add','f','plus'))),
  why=['Plain text by default and a match count are new, optional.'])
N('rprog',g,'Rename: renaming','RenameVideosScreen.kt (Processing, "Abort")',
  A('Renaming', busy('Renaming…','12 of 40 files',30), foot=bar(btn('Stop','o'))),
  B('Renaming', hero([('12 / 40','files')], prog(30))+brn('One Movie (2021).mkv','renamed','✓')+brn('Two Movie (2022).mkv','renamed','✓'), foot=bar(btn('Stop','o'))),
  why=['"Abort" → "Stop": files already renamed stay renamed.'])
O('rres',g,'RenameVideosScreen.kt (Results)', B('Renamed', hero([('2','renamed'),('0','failed')])+brn('One Movie (2021).mkv','was One.Movie.2021.1080p.BluRay.x264.mkv','✓')+brn('Two Movie (2022).mkv','was Two.Movie.2022.720p.WEBRip.x265.mkv','✓'), foot=bar(btn('Done','f')), lead='close'), name='Rename: result')
N('rfail',g,'Rename: result with failures or stopped early','RenameVideosScreen.kt (FAILED / SKIPPED / EXCLUDED rows)',
  A('Renamed', banner('warn','1 renamed, 2 not','Nothing was lost; those files keep their old names.','warn')+lst(row('ok','One Movie (2021).mkv','renamed'),row('warn','Two.Movie.2022.mkv','failed: the storage refused'),row('info','Six.Movie.2026.mkv','skipped: stopped before this file')), foot=bar(btn('Try the failed again','o','retry'),btn('Done','f')), lead='close'),
  B('Renamed', hero([('1','renamed'),('1','failed'),('1','skipped')], seqs(['done','bad','todo']))+brn('One Movie (2021).mkv','renamed','✓')+brn('Two.Movie.2022.mkv','the storage refused','Retry','err')+brn('Six.Movie.2026.mkv','stopped before this file','Skipped'), foot=bar(btn('Done','f')), lead='close'),
  why=['Retry of failed files is new, optional.'])
N('rundo',g,'Rename: undo (NOT in the app; optional new feature)','none: results only list old names "for manual revert"',
  A('Renamed', banner('ok','2 renamed','','okb')+card(row(None,'One Movie (2021).mkv','was One.Movie.2021.1080p.BluRay.x264.mkv')+row(None,'Two Movie (2022).mkv','was Two.Movie.2022.720p.WEBRip.x265.mkv'),'list'), foot=bar(btn('Undo','o','retry'),btn('Done','f')), ov=dialog('Put the old names back?','2 files get their earlier names again.',[('Cancel','t'),('Undo rename','f')]), lead='close'),
  B('Renamed', hero([('2','renamed')])+brn('One Movie (2021).mkv','One.Movie.2021.1080p.BluRay.x264.mkv','Undo')+brn('Two Movie (2022).mkv','Two.Movie.2022.720p.WEBRip.x265.mkv','Undo'), foot=bar(btn('Undo all','o','retry'),btn('Done','f')), lead='close'),
  none=NOT, why=['There is no undo today. This is a proposal only.'])

# ===== Settings =====
g='Settings and updates'
def Bset(ov=''): return B('Settings', bsettings_main, bsettings_more, ov=ov, rnav=2, ratio='1fr 1fr')
O('settings',g,'route settings', (B_settings(True), T_B_settings(True)), name='Settings', cur=['p_settings','p_settings2','pd_settings'])
def A_app(sel, mode=0):
    body = '<b>Design</b>'+dpick(sel)+'<b>Light or dark</b>'+seg(['System','Light','Dark'],mode)+'<small>The two choices are separate: each design has a light and a dark version.</small>'
    return (phone(top('Appearance'), body), tablet(top('Appearance'), body, '', nav=2))
def B_app():
    body = day('Design')+dpick(1)+day('Light or dark')+seg(['Auto','Light','Dark'],2)+'<p class="note">Changes at once. Running jobs are not touched.</p>'
    return (phone(top('Appearance'), body, dark=True, cls='B'), tablet(top('Appearance'), body, '', nav=2, dark=True, cls='B'))
N('theme',g,'Appearance: design picker and light/dark (NEW picker)','SettingsScreen.kt theme drop-down today', A_app(0), B_app(), ['pd_theme'],
  why=['Today: one drop-down for light/dark. New: a design choice (A by default) separate from it.','Each column shows the screen as it looks with that design chosen. Approved: the choice changes the look, not the layout.'])
ITEMS[-1]['extra'] = lambda: ('<h4>What will be built (approved): picking "Cutting room" keeps A\'s layout and only changes colours, type and shapes</h4><div class="strip">'
  + fig(phone(top('Split'), split_left+preview, bar(btn('Start split · 3 parts','f','cut')), dark=True, cls='B look'),'A layout, B look · phone',.64)
  + fig(tablet(top('Split'), split_left, h('Preview')+preview+h('Output')+outopts+btn('Start split · 3 parts','f','cut'), dark=True, cls='B look'),'A layout, B look · tablet',.62)+'</div>')
def upd_a(body): return A('Updates', card(body), rnav=2)
def upd_b(cells, body, foot=''): return B('Updates', hero(cells)+body, foot=foot, rnav=2)
N('updchk',g,'Update: checking or up to date','SettingsScreen.kt UpdateState',
  upd_a('<b>Version 0.0.16</b><small>You are up to date.</small>'+btn('Check again','n','retry')),
  upd_b([('0.0.16','installed'),('✓','up to date')], '', bar(btn('Check again','o','retry'))), ['p_settings2'])
chg = '<b>What changed</b><ul><li>Smooth seeking handles more videos</li><li>Faster AV1 reading</li></ul>'
N('updavail',g,'Update: new version','UpdateState.Available',
  upd_a('<b>Version 0.0.17 is ready</b><small>43.90 MB</small>'+chg+btn('Download','f')),
  upd_b([('0.0.17','new'),('43.9 MB','size')], card(chg), bar(btn('Later','o'),btn('Download','f'))))
N('upddl',g,'Update: downloading and checking the file','UpdateState.Downloading, Verifying',
  upd_a('<b>Downloading 0.0.17 · 62%</b>'+prog(62)+'<small>The file is checked before it is installed.</small>'),
  upd_b([('62%','downloaded'),('27 MB','of 43.9')], seqs(['now','todo','todo'],['download','check','install'])))
N('updperm',g,'Update: allow installing','UpdateState.NeedsInstallPermission',
  upd_a('<b>One permission needed</b><small>Android must allow Video Splitter to install its own update.</small>'+btn('Open Android settings','f')),
  upd_b([('0.0.17','downloaded')], seqs(['done','done','now'],['download','check','allow'])+'<p class="note">Allow "install unknown apps" for this app.</p>', bar(btn('Open settings','f'))))
N('updready',g,'Update: ready or installing','UpdateState.ReadyToInstall, Installing',
  upd_a('<b>Ready to install</b><small>The app restarts. Your jobs and settings stay.</small>'+btn('Install now','f')),
  upd_b([('0.0.17','checked')], seqs(['done','done','now'],['download','check','install']), bar(btn('Install now','f'))))
N('upderr',g,'Update: failed','UpdateState error (check / download / file check)',
  upd_a(banner('warn',"Couldn't check for updates",'Check the connection and try again.','err')+btn('Try again','f','retry')),
  upd_b([('0.0.16','installed')], seqs(['bad'],['no connection']), bar(btn('Try again','f','retry'))))

g='Title cleanup patterns'
brl2 = lst(*[row(None,t,x,sw(True)) for t,x in [('Site names','www.site.com -'),('Resolution','1080p, 4K'),('Video codec','x264, HEVC'),('Audio','AAC, Atmos'),('Source','BluRay, WEB-DL'),('HDR','HDR10, DV')]])
bprev = hero([], '<small class="old">www.example.site - Sample Film (2025) 1080p.mkv</small><b class="bt">Sample Film (2025).mkv</b>')
def Bc(ov=''): return B('Cleanup rules', bprev, day('Rules')+brl2, ov=ov, trail=ib('more'), foot=bar(btn('Add a rule','f','plus')), ratio='1.1fr 1fr')
def Ac(ov=''): return A('Cleanup rules', prev, h('Rules')+rl+btn('Add your own','n','plus'), ov=ov, trail=ib('more'))
O('cleanup',g,'route cleanup_patterns', Bc(), name='Cleanup rules: list', why=OLD['cleanup'][5])
steps = [('Start','www.example.site - Sample Film (2025) 1080p.mkv'),('Ending removed','www.example.site - Sample Film (2025) 1080p'),('Site name removed','Sample Film (2025) 1080p'),('Resolution removed','Sample Film (2025)')]
N('cleantest',g,'Cleanup rules: test a name (with the steps)','CleanupPatternsScreen "Live Preview Sandbox"; tablet "Sandbox & Trace"',
  A('Test a name', prev, h('Step by step')+card(''.join(row(None,v,k,chip(str(n+1))) for n,(k,v) in enumerate(steps)),'list')),
  B('Test a name', card(field('File name','www.example.site - Sample Film (2025) 1080p.mkv')+'<p class="note"><mark>www.example.site - </mark>Sample Film (2025)<mark> 1080p</mark>.mkv</p>')+hero([],'<small>Becomes</small><b class="bt">Sample Film (2025).mkv</b>'), day('Rules that matched')+brow('edit','Site names','removed "www.example.site - "','1','ok')+brow('edit','Resolution','removed "1080p"','2','ok')),
  ['p_cleanup','pd_cleanup'], ['t_cleanup'], why=['Today only the tablet shows the steps. Both directions show them on phone too.'])
N('cleanmenu',g,'Cleanup: menu (backup, restore, reset)','DropdownMenu · CleanupPatternsScreen / Tablet',
  Ac(menu(['Save rules to a file','Load rules from a file','Reset built-in rules'])),
  Bc(sheet(lst(row('share','Save rules to a file','JSON'),row('folder','Load rules from a file','Adds what is new'),row('retry','Reset built-in rules','Your own rules stay')))))
O('addrule',g,'AlertDialog (add) · CleanupPatternsScreen.kt; inline card on tablet', Bc(sheet('<b class="bt">Remove a word</b>'+field('Text','[MyTag]')+'<p class="note"><s>[MyTag] </s>Sample Film.mkv</p>'+lst(row(None,'Regular expression','',sw(False)))+btn('Add','f','plus'))), name='Cleanup: add a rule', cur=['pd_addpattern'])
edr = field('Name','Resolution')+field('Pattern','\\b(2160p|1080p|720p)\\b')+field('Replace with','(nothing)')
N('editrule',g,'Cleanup: edit a rule','AlertDialog "Edit Pattern" · phone and tablet',
  Ac(dialog('Edit rule',edr,[('Cancel','t'),('Save','f')])),
  Bc(sheet('<b class="bt">Resolution</b>'+edr+'<p class="note">Sample Film <s>1080p</s></p><div class="btns">'+btn('Cancel','o')+btn('Save','f')+'</div>')))
rst = 'Built-in rules go back to how they came, including ones you changed or turned off. Your own rules stay.'
N('reset',g,'Cleanup: reset built-in rules','AlertDialog · ResetPatternsDialog.kt',
  Ac(dialog('Reset built-in rules?',rst,[('Cancel','t'),('Reset','f')])), Bc(bsheet('Reset built-in rules?',rst,[('Reset','f'),('Cancel','t')])))
N('restore',g,'Cleanup: restore summary','AlertDialog RestoreOutcomeDialog',
  Ac(dialog('Rules loaded','2 added. 1 was already there: "Remove my tag".',[('OK','f')])),
  Bc(sheet('<b class="bt">Rules loaded</b>'+big(('2','added'),('1','already there'))+lst(row(None,'[MyTag]','same as "Remove my tag"'))+btn('OK','f'))))

g='Logs, licences, help'
bfiles = '<div class="chips">'+chip('Today · 527 B','sel')+chip('Yesterday · 341 B')+'</div>'
blog = card(''.join(f'<p class="log"><b>{t}</b> {m}</p>' for t,m in [('20:14:02','App started'),('20:15:40','Split started · 3 parts'),('20:18:21','Split done')]),'list')
def Al(m, s='', ov=''):
    t=top('Logs',trail=ib('share')+ib('more'))
    return (phone(t,m+s,overlay=ov), tablet(t,m,s,overlay=ov,ratio='1fr 2.4fr'))
def Bl(body, ov=''): return B('Logs', body, ov=ov, trail=ib('share')+ib('more'))
O('logs',g,'route logs', Bl(bfiles+blog), name='Logs')
N('logsempty',g,'Logs: empty','LogViewerScreen.kt (no logs / none selected)',
  Al(empty('jobs','No logs yet','Written when jobs run or something goes wrong.')),
  Bl(hero([('0','files'),('7','days kept')])+'<p class="note">Logs never leave this device by themselves.</p>'))
N('logsbig',g,'Logs: large file','LogViewerScreen.kt ("Showing last 500 KB")',
  Al(files, banner('info','Showing the last 500 KB','')+logs+btn('Load all (2.1 MB)','n')),
  Bl(bfiles+'<div class="chips">'+chip('Last 500 KB','sel')+chip('Load all 2.1 MB')+'</div>'+blog))
N('logsmenu',g,'Logs: menu','DropdownMenu · LogViewerScreen.kt',
  Al(files, logs, menu(['Clear all logs'])), Bl(bfiles+blog, sheet(lst(row('share',"Share today's log",''),row('del','Clear all logs','')))))
ct = "All diagnostic logs are deleted, except today's, which is emptied. This cannot be undone."
O('logclear',g,'AlertDialog · LogViewerScreen.kt', Bl(bfiles+blog, bsheet('Clear all logs?',ct,[('Clear all','f'),('Cancel','t')])), name='Logs: clear all', a=Al(files,logs,dialog('Clear all logs?',ct,[('Cancel','t'),('Clear all','f')])), why=['Standard confirm; keep the exact promise about today\'s log.'])
O('oss',g,'route oss_notices', B('Licences', hero([('24','libraries'),('0','GPL')])+lst(*[row(None,n,l,'<span class="link">↗</span>') for n,l in [('FFmpegKit','LGPL-3.0'),('dav1d','BSD-2-Clause'),('libass','ISC'),('FreeType','FTL'),('FriBidi','LGPL-2.1')]])), name='Open source licences')
O('help',g,'route help', B('Help', '<div class="chips">'+chip('Split','sel')+chip('Merge')+chip('Smooth')+chip('Tracks')+chip('Rename')+'</div>'+card('<small>Where cuts land</small>'+timeline([('1',1),('2',1),('3',1)])), card('<ol><li>Press New, then Split.</li><li>Choose a preset.</li><li>Hold to start. You can leave the app.</li></ol>')), name='Help')

# ---------------- verification against the code ----------------
ROOT='D:/Repos/splitandmerge/app/src/main/kotlin/com/splitandmerge/mkvslice/'
routes = re.findall(r'composable\(\s*(?:route\s*=\s*)?Routes\.(\w+)', open(ROOT+'ui/nav/AppNav.kt',encoding='utf-8').read())
ROUTE_KEYS = dict(ONBOARDING='onboarding',LIBRARY='library',FILE_DETAILS='details',SPLIT_CONFIG='split',SPLIT_MANY='several',SMOOTH='smooth',SPLIT_CONFIRM='confirm',
  JOB_PROGRESS='progress',SPLIT_RESULT='splitres',MERGE_ORDER='mergeorder',MERGE_CONFIG='mergecfg',MERGE_RESULT='mergeres',SETTINGS='settings',HELP='help',RENAME_VIDEOS='rhome',
  LOGS='logs',CLEANUP_PATTERNS='cleanup',OSS_NOTICES='oss',DEFAULT_TRACKS_FLOW='dhome')
CALLS = {
 'ui/cleanup/CleanupPatternsScreen.kt':['cleanmenu','addrule','editrule','restore'],
 'ui/cleanup/CleanupPatternsScreenTablet.kt':['cleanmenu','editrule'],
 'ui/cleanup/ResetPatternsDialog.kt':['reset'], 'ui/components/FirstRunDialog.kt':['first'],
 'ui/components/FolderValidationDialog.kt':['gone'], 'ui/components/JobDetailSheet.kt':['jobfail'],
 'ui/dialogs/CleanupPreviewSheet.kt':['cleanprev'],'ui/dialogs/ContainerPromotionSheet.kt':['promote'],'ui/dialogs/FolderCollisionSheet.kt':['collision'],
 'ui/library/LibraryShared.kt':['interrupted'], 'ui/logs/LogViewerScreen.kt':['logclear','logsmenu'],
 'ui/rename/RenameVideosScreen.kt':['redit'], 'ui/settings/SettingsScreen.kt':['theme'],
 'ui/smooth/SmoothScreen.kt':['smoothwarn'], 'ui/splitmany/SplitManyScreen.kt':['severalspace'],
}
found = {}
for f in glob.glob(ROOT+'**/*.kt',recursive=True):
    n = 0
    for line in open(f,encoding='utf-8'):
        if line.lstrip().startswith(('import','fun ','private fun ','internal fun ')): continue
        n += len(re.findall(r'\b(?:AlertDialog|ModalBottomSheet|DropdownMenu|ExposedDropdownMenu)\(', line))
    if n: found[f.replace('\\','/').split('mkvslice/',1)[1]] = n
keys = [it['key'] for it in ITEMS]
problems = []
if len(keys)!=len(set(keys)): problems.append('duplicate keys')
for r in routes:
    if ROUTE_KEYS.get(r) not in keys: problems.append('route '+r)
for f,n in found.items():
    if len(CALLS.get(f,[]))!=n: problems.append(f'{f}: {n} call sites, mapped {len(CALLS.get(f,[]))}')
    for k in CALLS.get(f,[]):
        if k not in keys: problems.append(f'{f}: no item {k}')
for it in ITEMS:
    for d,ph,tb in [(d,*st[k]) for st in (it.get('states') or [(None,it['a'],it['b'])]) for k,d in ((1,'a'),(2,'b'))]:
        if 'class="dev ph' not in ph or 'class="dev tb' not in tb: problems.append(it['key']+' '+d)
        if d=='b' and (' B ' not in ph or ' B ' not in tb): problems.append(it['key']+' B not in B style')
print('routes',len(routes),'call sites',sum(found.values()),'items',len(ITEMS),'problems',problems)
assert not problems

# ---------------- page ----------------
def shots(names, kind):
    cap = lambda n: 'today, dark' if n.startswith('pd') else ('today, tablet' if n.startswith('t_') else 'today, phone')
    return ''.join(f'<figure><img src="shots/{n}.jpg" class="s-{kind}"><figcaption>{cap(n)}</figcaption></figure>' for n in names)
def scaled(d,k): return f'<div class="fit" style="--k:{k}">{d}</div>'
def fig(d,cap,k): return f'<figure>{scaled(d,k)}<figcaption>{cap}</figcaption></figure>'
CSS = open(os.path.join(HERE,'style.css'),encoding='utf-8').read() + open(os.path.join(HERE,'style2.css'),encoding='utf-8').read()
def direction(label, items): return f'<div class="dir"><h4>{label}</h4><div class="strip">{"".join(items)}</div></div>'
def section(n,it):
    cur = shots(it['cur'],'p')+shots(it['curt'],'t')
    if not cur: cur = f'<div class="none n">{it["none"]}</div>'
    else:
        if not it['curt']: cur += f'<div class="none m">{it["none"]}<br>(tablet)</div>'
        if not it['cur']: cur += f'<div class="none m">{it["none"]}<br>(phone)</div>'
    why = '<ul>'+''.join(f'<li>{w}</li>' for w in it['why'])+'</ul>' if it['why'] else ''
    states = it.get('states') or [(None, it['a'], it['b'])]
    body = ''
    for label,a,b in states:
        body += (f'<h4>{label}</h4>' if label else '')
        body += f'<div class="strip pairAB"><span class="lab">A</span>{fig(a[0],"A · phone",.64)}{fig(a[1],"A · tablet",.62)}</div>'
        body += f'<div class="strip pairAB"><span class="lab">B</span>{fig(b[0],"B · phone",.64)}{fig(b[1],"B · tablet",.62)}</div>'
    if it.get('extra'): body += it['extra']()
    return (f'<section class="screen" id="s-{it["key"]}"><h3>{n}. {it["name"]}</h3><p class="srcl">{it["src"]}</p>{why}'
            f'<div class="strip cur">{cur}</div>{body}</section>')
def checklist():
    out = ['<section class="screen" id="checklist"><h2>Checklist: every screen, dialog, sheet, menu and state</h2>',
      f'<p>{len(ITEMS)} items. Checked by script against the code: {len(routes)} routes in AppNav and {sum(found.values())} places that open a dialog, sheet or menu. ✓ = phone and tablet mock-up. States without their own dialog were listed by reading the screens.</p><div class="cl">']
    n=0; grp=None
    for it in ITEMS:
        n+=1
        if it['group']!=grp: grp=it['group']; out.append(f'<h5>{grp}</h5>')
        today = 'captured' if (it['cur'] or it['curt']) else it['none'].lower()
        out.append(f'<div><a href="#s-{it["key"]}">{n}. {it["name"]}</a><em>A ✓</em><em>B ✓</em><small>{today}</small></div>')
    out.append('</div></section>'); return ''.join(out)
def page(body, extra=''):
    return f'<!DOCTYPE html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Video Splitter redesign</title><style>{CSS}{extra}</style></head><body>{body}</body></html>'
exec(src[src.index('MAIN = ['):src.index('def mainsec')])
MAIN[1][4].append(fig(A_byte('number'),'A · exact byte copy',.72)); MAIN[1][5].append(fig(B_byte('number'),'B · exact byte copy',.72))
def mainsec(key,name,cur,curt,a,b):
    return f'<section class="screen" id="m-{key}"><h3>{name}</h3><div class="strip">{shots(cur,"p")}{shots(curt,"t")}</div>{direction("A · Guided (recommended)",a)}{direction("B · Cutting room",b)}</section>'
exec(src[src.index('def portraits'):src.index('def page(body')])
head = '''<header class="page"><h1>Video Splitter: redesign proposal</h1>
<p>Design only; no app code was changed. Every item is drawn in both directions, on phone and tablet.</p><p><b>Approved:</b> A\'s layout, with B as a look you can pick in Settings, separately from light/dark (screen 65). The other B drawings show B\'s own layouts for reference; they will not be built. Nothing is built before the next release.</p>
<div class="pick"><div><b>A · Guided (recommended)</b><br>Home is five task tiles with jobs under them; teal Material 3; one bottom action; list + detail on tablet. Easiest to learn, smallest change.</div>
<div><b>B · Cutting room</b><br>Home is the job queue with a "New" button and a running-job bar; video shown as segments and marks; dialogs are bottom sheets; dark first, amber. Faster for heavy users, more work.</div></div>
<p>"Today" pictures: CI walkthrough (run 51995725419), this tablet and a local emulator. All names in the designs are made up. A is drawn light and B dark; the main screens show both themes.</p>
<p><label><input type="checkbox" onchange="document.querySelectorAll('.screen .dev').forEach(d=>d.classList.toggle('flip',this.checked))"> Show the opposite light/dark everywhere</label></p></header>'''
full = head + checklist() + '<h2>Main screens side by side</h2>' + ''.join(mainsec(*m) for m in MAIN) + portraits() + '<h2>All screens</h2>' + ''.join(section(n+1,it) for n,it in enumerate(ITEMS))
open(OUT+'index.html','w',encoding='utf-8').write(page(full))
names = []
def part(name, body, width=1080):
    names.append(name)
    open(OUT+f'_r_{name}.html','w',encoding='utf-8').write(page(body,f'body{{width:{width}px;margin:0;padding:8px 14px;max-width:none}}'))
part('00_checklist', checklist())
for m in MAIN: part('main_'+m[0], mainsec(*m), 1560)
part('portrait', portraits(), 1560)
for n,it in enumerate(ITEMS): part(f'{n+1:02d}_{it["key"]}', section(n+1,it))
open(os.path.join(HERE,'names.txt'),'w').write('\n'.join(names))
