from PIL import Image
C='wk_51995725419/app-walkthrough-branch-34/screenshots/'
O='D:/Repos/splitandmerge/AI/plans/2026-12-27-redesign/shots/'
def save(src,name,w,top=0,bot=0):
    im=Image.open(src).convert('RGB'); W,H=im.size
    im=im.crop((0,int(H*top),W,H-int(H*bot)))
    if im.width>w: im=im.resize((w,int(im.height*w/im.width)),Image.LANCZOS)
    im.save(O+name+'.jpg',quality=82)
ci={'library':'60_library_jobs','library_empty':'03_library_empty','first_run':'01_first_run','notif':'00_notifications','settings':'04_settings','settings2':'04_settings_2',
'details':'10_split_2_after_pick','split':'10_split_3_config','split_byte':'30_byte_split_3b_config_byte','tracks':'64_tracks_3a_tracks_2','confirm':'10_split_4_confirm_1',
'several':'65_several_1','progress':'82_running_job','waiting':'80_waiting_job','split_result':'10_split_5_result','merge_empty':'20_merge_1_order_empty','merge_order':'20_merge_2_order','merge_byte':'31_byte_merge_2_order',
'merge_config':'20_merge_3_config','merge_result':'20_merge_4_result','smooth_empty':'80_smooth_1_empty','smooth':'81_smooth_1_folder','smooth_result':'80_smooth_4_result',
'def_home':'40_defaults_1_home','def_list':'40_defaults_4_ready','def_editor':'40_defaults_3_editor','def_result':'40_defaults_6_result','ren_home':'50_rename_1_home','ren_preview':'51_rename_1_preview','ren_result':'52_rename_results',
'cleanup':'05_cleanup_patterns','logs':'06_logs','oss':'07_oss_notices','help':'08_help','failed':'62_failed_details','resume':'88_job_to_resume'}
for k,v in ci.items():
    if k=='notif': continue
    save(C+v+'.png','p_'+k,360)
ct={'t_details':'74_tablet_after_pick','t_split':'75_tablet_split_config','t_def_home':'73_tablet_defaults','t_failed':'77_tablet_failed_job','t_failed_sheet':'78_tablet_failed_details','t_empty':'79_tablet_empty','t_folder':'79_tablet_folder_gone_2','t_land_library':'76_tablet_sideways_library','t_land_cleanup':'76_tablet_sideways_cleanup','t_land_rename':'76_tablet_sideways_rename'}
for k,v in ct.items(): save(C+v+'.png',k,720 if 'land' in k else 560, 0.0 , 0.0)
rt={'t_library':'01_library','t_settings':'20_settings','t_cleanup':'22_cleanup','t_logs':'23_logs','t_oss':'24_oss','t_help':'25_help','t_rename':'30_rename_home'}
for k,v in rt.items(): save('tab/'+v+'.png',k,560,0.022,0.0)
for k,v in {'pd_library':'d03_library_jobs','pd_settings':'d10_settings','pd_split':'d31_config','pd_smooth':'d22_smooth_one','pd_details':'d30_details','pd_confirm':'d33_confirm','pd_cleanup':'d12_cleanup','pd_addpattern':'d13_add_pattern','pd_theme':'d11_theme_menu','pd_smooth_empty':'d20_smooth_empty','pd_def_home':'d21_defaults_home'}.items(): save('phone/'+v+'.png',k,360)
