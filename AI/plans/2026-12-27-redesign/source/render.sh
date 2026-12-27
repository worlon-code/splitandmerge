O=D:/Repos/splitandmerge/AI/plans/2026-12-27-redesign
E="/c/Program Files (x86)/Microsoft/Edge/Application/msedge.exe"
mkdir -p $O/renders
for spec in main_lib:2000 main_split:2000 main_smooth:2000 main_settings:2000 portrait:900 screen_failed:1500 screen_mergeorder:1500 screen_details:1500 screen_rprev:1500 screen_cleanup:1500 screen_dlist:1500 screen_jobs:1500 screen_progress:1500; do
 k=${spec%:*}; h=${spec#*:}
 "$E" --headless=new --disable-gpu --hide-scrollbars --user-data-dir="<scratch>/edge" --window-size=1600,$h --screenshot="$O/renders/$k.png" "file:///$O/_r_$k.html" >/dev/null 2>&1
done
ls -la $O/renders
