package com.xstream.player;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.view.View;
import android.view.MotionEvent;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.widget.*;
import android.graphics.Color;
import android.net.Uri;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.TrackSelectionDialogBuilder;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import org.videolan.libvlc.LibVLC;
import org.videolan.libvlc.Media;
import org.videolan.libvlc.MediaPlayer;
import org.videolan.libvlc.util.VLCVideoLayout;
import androidx.media3.ui.PlayerView;
import java.util.*;
import java.util.concurrent.*;
import org.json.JSONObject;

public class XtreamCatalogActivity extends Activity {
 private XtreamRepository.Account account;
 private XtreamRepository repository;
 private final ExecutorService worker=Executors.newSingleThreadExecutor();
 private final ArrayList<XtreamRepository.Item> items=new ArrayList<>(), all=new ArrayList<>();
 private LinearLayout root; private Spinner category; private EditText search; private ListView list; private TextView title,status; private PlayerView video; private ExoPlayer player; private VLCVideoLayout vlcVideo; private LibVLC libVLC; private MediaPlayer vlcPlayer; private Button engineButton; private boolean useVlc=false,vlcFallbackAttempted=false; private String currentUrl,currentName; private int resizeMode=AspectRatioFrameLayout.RESIZE_MODE_FIT;
 private TextView gestureOsd;
 private float gestureStartY,gestureStartBrightness;
 private int gestureStartVolume,gestureSide;
 private boolean gestureActive;
 private final Handler gestureHandler=new Handler(Looper.getMainLooper()); private String kind="LIVE"; private boolean episodes=false;
 private int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
 private TextView label(String s,int z,int c){TextView t=new TextView(this);t.setText(s);t.setTextSize(z);t.setTextColor(c);return t;}
 private android.graphics.drawable.GradientDrawable surface(int top,int bottom){
  android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable(
   android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,new int[]{top,bottom});
  d.setCornerRadius(dp(14));d.setStroke(dp(1),0x553F3560);return d;
 }
 private Button btn(String s){Button b=new Button(this);b.setText(s);b.setTextColor(0xFFF7F3FF);b.setTextSize(11);b.setAllCaps(false);b.setBackground(surface(0xFF49336E,0xFF241B38));b.setPadding(dp(10),0,dp(10),0);return b;}
 @Override public void onCreate(Bundle b){super.onCreate(b);String h=getIntent().getStringExtra("server"),u=getIntent().getStringExtra("username"),p=getIntent().getStringExtra("password");if(h==null||u==null||p==null){finish();return;}account=new XtreamRepository.Account(h,u,p,"mkv");repository=new XtreamRepository(account);ui();load("LIVE");}
 private void ui(){
  root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(10),dp(8),dp(10),dp(8));root.setBackgroundColor(0xFF090812);
  LinearLayout bar=new LinearLayout(this);bar.setGravity(android.view.Gravity.CENTER_VERTICAL);bar.setPadding(dp(8),dp(4),dp(6),dp(4));bar.setBackground(surface(0xFF241D35,0xFF14101F));Button back=btn("‹  KEMBALI");back.setOnClickListener(v->finish());bar.addView(back);title=label("XSTREAM",18,-1);bar.addView(title,new LinearLayout.LayoutParams(0,-2,1));Button epg=btn("EPG");epg.setOnClickListener(v->epg());bar.addView(epg);engineButton=btn("MEDIA3");engineButton.setOnClickListener(v->toggleEngine());bar.addView(engineButton);root.addView(bar);
  LinearLayout tabs=new LinearLayout(this);tabs.setPadding(dp(3),dp(5),dp(3),dp(5));tabs.setBackground(surface(0xFF1B1628,0xFF100D19));tab(tabs,"LIVE","LIVE");tab(tabs,"FILM","VOD");tab(tabs,"SERIES","SERIES");root.addView(tabs);
  category=new Spinner(this);category.setBackground(surface(0xFF29213B,0xFF191426));LinearLayout.LayoutParams categoryLp=new LinearLayout.LayoutParams(-1,dp(44));categoryLp.topMargin=dp(7);root.addView(category,categoryLp);
  search=new EditText(this);search.setSingleLine(true);search.setTextColor(0xFFF4F0FF);search.setHintTextColor(0xFF9B93AE);search.setHint("Cari channel, film, atau series…");search.setPadding(dp(14),0,dp(14),0);search.setBackground(surface(0xFF302744,0xFF191426));LinearLayout.LayoutParams searchLp=new LinearLayout.LayoutParams(-1,dp(48));searchLp.topMargin=dp(6);root.addView(search,searchLp);
  search.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int count,int after){}public void onTextChanged(CharSequence s,int st,int before,int count){filter();}public void afterTextChanged(android.text.Editable e){}});
  boolean landscape=getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;
  LinearLayout content=new LinearLayout(this);content.setOrientation(landscape?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
  LinearLayout.LayoutParams contentLp=new LinearLayout.LayoutParams(-1,0,1f);contentLp.topMargin=dp(6);root.addView(content,contentLp);
  list=new ListView(this);list.setBackgroundColor(0xFF090812);list.setDivider(new android.graphics.drawable.ColorDrawable(0xFF292238));list.setDividerHeight(dp(5));
  video=new PlayerView(this);video.setUseController(true);
  vlcVideo=new VLCVideoLayout(this);vlcVideo.setBackgroundColor(Color.BLACK);vlcVideo.setVisibility(View.GONE);
  android.widget.FrameLayout videoFrame=new android.widget.FrameLayout(this);videoFrame.setBackground(surface(0xFF171321,0xFF08070D));
  videoFrame.addView(video,new android.widget.FrameLayout.LayoutParams(-1,-1));
  videoFrame.addView(vlcVideo,new android.widget.FrameLayout.LayoutParams(-1,-1));
  video.setOnTouchListener((v,event)->handleVideoGesture(v,event));
  gestureOsd=label("",15,0xFFFFFFFF);gestureOsd.setGravity(android.view.Gravity.CENTER);
  gestureOsd.setPadding(dp(18),dp(12),dp(18),dp(12));
  gestureOsd.setBackground(surface(0xE52B2540,0xE5161422));
  gestureOsd.setVisibility(View.GONE);gestureOsd.setClickable(false);
  android.widget.FrameLayout.LayoutParams osdLp=new android.widget.FrameLayout.LayoutParams(-2,-2,android.view.Gravity.CENTER);
  videoFrame.addView(gestureOsd,osdLp);
  if(landscape){
   content.addView(list,new LinearLayout.LayoutParams(0,-1,0.54f));
   LinearLayout.LayoutParams videoLp=new LinearLayout.LayoutParams(0,-1,0.46f);videoLp.leftMargin=dp(8);content.addView(videoFrame,videoLp);
  }else{
   content.addView(list,new LinearLayout.LayoutParams(-1,0,1f));
   LinearLayout.LayoutParams videoLp=new LinearLayout.LayoutParams(-1,dp(205));videoLp.topMargin=dp(8);content.addView(videoFrame,videoLp);
  }
  LinearLayout playerTools=new LinearLayout(this);playerTools.setGravity(android.view.Gravity.CENTER);playerTools.setPadding(0,dp(5),0,0);
  Button audioTool=btn("AUDIO");audioTool.setOnClickListener(v->showTrackSelection("Pilih audio",C.TRACK_TYPE_AUDIO));
  Button subtitleTool=btn("SUBTITLE");subtitleTool.setOnClickListener(v->showTrackSelection("Pilih subtitle",C.TRACK_TYPE_TEXT));
  Button screenTool=btn("FIT");screenTool.setOnClickListener(v->cycleResizeMode(screenTool));
  playerTools.addView(audioTool,new LinearLayout.LayoutParams(0,dp(42),1));
  LinearLayout.LayoutParams subtitleLp=new LinearLayout.LayoutParams(0,dp(42),1);subtitleLp.leftMargin=dp(6);playerTools.addView(subtitleTool,subtitleLp);
  LinearLayout.LayoutParams screenLp=new LinearLayout.LayoutParams(0,dp(42),1);screenLp.leftMargin=dp(6);playerTools.addView(screenTool,screenLp);
  root.addView(playerTools);
  status=label("SIAP",11,0xFFD8C9F4);status.setPadding(dp(10),dp(8),dp(10),dp(8));status.setBackground(surface(0xFF211A30,0xFF14101F));LinearLayout.LayoutParams statusLp=new LinearLayout.LayoutParams(-1,-2);statusLp.topMargin=dp(6);root.addView(status,statusLp);setContentView(root);
  category.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onNothingSelected(android.widget.AdapterView<?> a){}public void onItemSelected(android.widget.AdapterView<?> a,View v,int p,long id){filter();}});
  list.setOnItemClickListener((a,v,p,id)->choose(items.get(p)));
 }
 private boolean handleVideoGesture(View view,MotionEvent event){
  AudioManager audio=(AudioManager)getSystemService(AUDIO_SERVICE);
  switch(event.getActionMasked()){
   case MotionEvent.ACTION_DOWN:
    gestureStartY=event.getY();gestureSide=event.getX()<view.getWidth()/2f?0:1;
    gestureStartVolume=audio.getStreamVolume(AudioManager.STREAM_MUSIC);
    float current=getWindow().getAttributes().screenBrightness;
    gestureStartBrightness=current<0f?0.5f:current;gestureActive=false;
    return false;
   case MotionEvent.ACTION_MOVE:
    float dy=gestureStartY-event.getY();
    if(!gestureActive&&Math.abs(dy)>dp(12))gestureActive=true;
    if(!gestureActive)return false;
    float delta=dy/Math.max(1f,view.getHeight());
    if(gestureSide==0){
     float brightness=Math.max(0.05f,Math.min(1f,gestureStartBrightness+delta));
     android.view.WindowManager.LayoutParams attrs=getWindow().getAttributes();attrs.screenBrightness=brightness;getWindow().setAttributes(attrs);
     showGestureOsd("☼  Kecerahan  "+Math.round(brightness*100)+"%");
    }else{
     int max=audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
     int volume=Math.max(0,Math.min(max,gestureStartVolume+Math.round(delta*max)));
     audio.setStreamVolume(AudioManager.STREAM_MUSIC,volume,0);
     showGestureOsd("♫  Volume  "+Math.round(volume*100f/Math.max(1,max))+"%");
    }
    return true;
   case MotionEvent.ACTION_UP:
   case MotionEvent.ACTION_CANCEL:
    if(gestureActive){gestureHandler.postDelayed(()->{if(gestureOsd!=null)gestureOsd.setVisibility(View.GONE);},850);return true;}
    return false;
   default:return gestureActive;
  }
 }
 private void showGestureOsd(String message){
  if(gestureOsd==null)return;gestureOsd.setText(message);gestureOsd.setVisibility(View.VISIBLE);
  gestureHandler.removeCallbacksAndMessages(null);
 }
 private void tab(LinearLayout row,String s,String k){Button b=btn(s);b.setOnClickListener(v->{episodes=false;category.setVisibility(View.VISIBLE);search.setVisibility(View.VISIBLE);search.setText("");title.setText("XSTREAM");load(k);});row.addView(b,new LinearLayout.LayoutParams(0,dp(44),1));}
 private void load(String k){kind=k;status.setText("Memuat "+k+"…");worker.execute(()->{try{ArrayList<XtreamRepository.Item> data="LIVE".equals(k)?repository.getLive():"VOD".equals(k)?repository.getVod():repository.getSeries();runOnUiThread(()->{all.clear();all.addAll(data);episodes=false;list.setOnItemClickListener((parent,view,position,id)->choose(items.get(position)));LinkedHashSet<String> cats=new LinkedHashSet<>();cats.add("Semua kategori");for(XtreamRepository.Item i:data)cats.add(i.categoryName);category.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,new ArrayList<>(cats)));status.setText(data.size()+" item");});}catch(Exception e){runOnUiThread(()->status.setText("Gagal: "+msg(e)));}});}
 private void filter(){if(episodes)return;String c=category.getSelectedItem()==null?"Semua kategori":category.getSelectedItem().toString();String q=search==null?"":search.getText().toString().trim().toLowerCase(Locale.ROOT);items.clear();for(XtreamRepository.Item i:all)if(("Semua kategori".equals(c)||c.equals(i.categoryName))&&(q.isEmpty()||(i.name!=null&&i.name.toLowerCase(Locale.ROOT).contains(q))||(i.categoryName!=null&&i.categoryName.toLowerCase(Locale.ROOT).contains(q))))items.add(i);ArrayList<String> names=new ArrayList<>();for(XtreamRepository.Item i:items)names.add(i.name+" • "+i.categoryName);list.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_list_item_1,names){public View getView(int p,View v,android.view.ViewGroup g){TextView t=(TextView)super.getView(p,v,g);t.setTextColor(0xFFF4F0FF);t.setTextSize(14);t.setPadding(dp(14),dp(14),dp(8),dp(14));t.setBackground(surface(0xFF211B31,0xFF15111F));return t;}});}
 private void choose(XtreamRepository.Item i){if(i.kind==XtreamRepository.Kind.SERIES){series(i);return;}if(i.kind==XtreamRepository.Kind.VOD){movie(i);return;}play(i.streamUrl,i.name);}
 private void series(XtreamRepository.Item s){status.setText("Memuat episode…");worker.execute(()->{try{ArrayList<XtreamRepository.Item> data=repository.getSeriesEpisodes(s.id);runOnUiThread(()->{episodes=true;category.setVisibility(View.GONE);search.setVisibility(View.GONE);title.setText(s.name);items.clear();items.addAll(data);ArrayList<String> names=new ArrayList<>();for(XtreamRepository.Item i:data)names.add(i.categoryName+" • "+i.name);list.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_list_item_1,names){public View getView(int p,View v,android.view.ViewGroup g){TextView t=(TextView)super.getView(p,v,g);t.setTextColor(0xFFF4F0FF);t.setTextSize(14);t.setPadding(dp(14),dp(14),dp(8),dp(14));t.setBackground(surface(0xFF29213B,0xFF191426));return t;}});list.setOnItemClickListener((a,v,p,id)->play(items.get(p).streamUrl,items.get(p).name));status.setText(data.size()+" episode • "+s.name);});}catch(Exception e){runOnUiThread(()->status.setText("Episode gagal: "+msg(e)));}});}
 private void movie(XtreamRepository.Item i){worker.execute(()->{try{JSONObject info=repository.getVodInfo(i.id);JSONObject d=info.optJSONObject("movie_data");String ext=d==null?i.extension:d.optString("container_extension",i.extension);String url=account.streamUrl(XtreamRepository.Kind.VOD,i.id,ext);runOnUiThread(()->play(url,i.name));}catch(Exception e){runOnUiThread(()->status.setText("Film gagal: "+msg(e)));}});}
 private void epg(){if(!"LIVE".equals(kind)){status.setText("EPG hanya untuk Live TV");return;}if(all.isEmpty()){status.setText("Daftar channel Live belum dimuat");return;}ArrayList<XtreamRepository.Item> channels=new ArrayList<>();for(XtreamRepository.Item item:all)if(item.kind==XtreamRepository.Kind.LIVE)channels.add(item);if(channels.isEmpty()){status.setText("Tidak ada channel Live untuk EPG");return;}String[] names=new String[channels.size()];for(int i=0;i<channels.size();i++)names[i]=channels.get(i).name;new AlertDialog.Builder(this).setTitle("Pilih channel • "+channels.size()).setItems(names,(d,p)->fetchEpg(channels.get(p))).setNegativeButton("Tutup",null).show();}
 private void fetchEpg(XtreamRepository.Item ch){status.setText("Memuat jadwal • "+ch.name+"…");worker.execute(()->{try{ArrayList<XtreamRepository.Program> data=repository.getShortEpg(ch.id,20);data.removeIf(p->p==null||p.startTimestamp<=0||p.endTimestamp<=p.startTimestamp);data.sort(Comparator.comparingLong(p->p.startTimestamp));runOnUiThread(()->{if(data.isEmpty()){status.setText("EPG kosong atau jadwal tidak valid dari server");return;}String[] rows=new String[data.size()];for(int i=0;i<data.size();i++){XtreamRepository.Program p=data.get(i);rows[i]=programState(p)+"  "+timeRange(p.startTimestamp,p.endTimestamp)+" • "+p.title;}new AlertDialog.Builder(this).setTitle("Jadwal EPG • "+ch.name).setItems(rows,(d,p)->showProgram(ch,data.get(p))).setPositiveButton("Tutup",null).show();status.setText("EPG dimuat • "+data.size()+" program");});}catch(Exception e){runOnUiThread(()->status.setText("EPG gagal: "+msg(e)));}});}
 private long timestampMillis(long value){if(value<=0)return 0L;return value<100000000000L?value*1000L:value;}
 private String time(long value){long millis=timestampMillis(value);if(millis<=0)return "--:--";return new java.text.SimpleDateFormat("HH:mm",Locale.getDefault()).format(new Date(millis));}
 private String timeRange(long start,long end){return time(start)+"–"+time(end);}
 private String programState(XtreamRepository.Program program){long now=System.currentTimeMillis(),start=timestampMillis(program.startTimestamp),end=timestampMillis(program.endTimestamp);if(start<=now&&end>now)return "SEDANG TAYANG";if(end<=now)return "ARSIP";return "BERIKUTNYA";}
 private void showProgram(XtreamRepository.Item ch,XtreamRepository.Program program){long start=timestampMillis(program.startTimestamp),end=timestampMillis(program.endTimestamp);boolean ended=start>0&&end>start&&end<=System.currentTimeMillis();String schedule=programState(program)+"\nJadwal: "+timeRange(program.startTimestamp,program.endTimestamp);String description=program.description==null||program.description.trim().isEmpty()?"Informasi program tidak tersedia.":program.description.trim();AlertDialog.Builder b=new AlertDialog.Builder(this).setTitle(program.title==null||program.title.trim().isEmpty()?"Program TV":program.title).setMessage(schedule+"\n\n"+description).setNegativeButton("Tutup",null);if(ended&&ch.tvArchive)b.setPositiveButton("Putar Catch-up",(d,w)->playCatchup(ch,program));else if(ended)b.setPositiveButton("Arsip tidak tersedia",null);else b.setPositiveButton("OK",null);b.show();}
 private void playCatchup(XtreamRepository.Item ch,XtreamRepository.Program program){worker.execute(()->{try{long start=timestampMillis(program.startTimestamp);long end=timestampMillis(program.endTimestamp);long now=System.currentTimeMillis();if(!ch.tvArchive)throw new Exception("Provider tidak menandai channel ini memiliki arsip.");if(start<=0||end<=start||end>now)throw new Exception("Arsip belum tersedia untuk jadwal ini.");if(ch.tvArchiveDurationDays>0&&start<now-ch.tvArchiveDurationDays*86400000L)throw new Exception("Jadwal sudah melewati batas arsip provider.");int duration=(int)Math.max(1,Math.min(1440,(end-start+59999L)/60000L));String url=account.catchupUrl(ch.id,new Date(start),duration,ch.extension);runOnUiThread(()->play(url,"Catch-up • "+program.title));}catch(Exception e){runOnUiThread(()->status.setText("Catch-up gagal: "+msg(e)));}});}
 private void showTrackSelection(String heading,int trackType){
  if(useVlc){
   status.setText("Pilihan audio/subtitle saat ini tersedia pada engine Media3. Ganti engine untuk mengaturnya.");
   return;
  }
  if(player==null){status.setText("Putar stream terlebih dahulu");return;}
  try{
   TrackSelectionDialogBuilder builder=new TrackSelectionDialogBuilder(this,heading,player,trackType);
   builder.setShowDisableOption(trackType==C.TRACK_TYPE_TEXT);
   builder.build().show();
  }catch(Exception e){status.setText("Pilihan track tidak tersedia: "+msg(e));}
 }
 private void cycleResizeMode(Button button){
  if(useVlc){
   status.setText("Pengaturan ukuran layar ini saat ini hanya berlaku pada engine Media3.");
   return;
  }
  int[] modes={AspectRatioFrameLayout.RESIZE_MODE_FIT,AspectRatioFrameLayout.RESIZE_MODE_FILL,AspectRatioFrameLayout.RESIZE_MODE_ZOOM,AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH,AspectRatioFrameLayout.RESIZE_MODE_FIXED_HEIGHT};
  String[] labels={"FIT","FILL","ZOOM","LEBAR","TINGGI"};
  int next=0;for(int i=0;i<modes.length;i++)if(modes[i]==resizeMode)next=(i+1)%modes.length;
  resizeMode=modes[next];video.setResizeMode(resizeMode);button.setText(labels[next]);status.setText("Mode layar: "+labels[next]);
 }
 private void toggleEngine(){
  useVlc=!useVlc;engineButton.setText(useVlc?"VLC":"MEDIA3");
  if(!useVlc)vlcFallbackAttempted=false;
  if(currentUrl!=null)play(currentUrl,currentName==null?"Stream":currentName);
  else status.setText(useVlc?"Engine alternatif dipilih":"Engine Media3 dipilih");
 }
 private void play(String url,String name){
  if(url==null||url.trim().isEmpty()){status.setText("URL stream kosong");return;}
  boolean sameStream=url.equals(currentUrl);
  if(!sameStream){useVlc=false;vlcFallbackAttempted=false;engineButton.setText("MEDIA3");}
  currentUrl=url;currentName=name;
  if(useVlc){playWithVlc(url,name);return;}
  try{
   vlcVideo.setVisibility(View.GONE);video.setVisibility(View.VISIBLE);
   if(vlcPlayer!=null)vlcPlayer.stop();
   if(player==null){
    DefaultHttpDataSource.Factory http=new DefaultHttpDataSource.Factory()
      .setUserAgent("Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36 XStream/1.0")
      .setConnectTimeoutMs(15000).setReadTimeoutMs(30000)
      .setAllowCrossProtocolRedirects(true);
    DefaultMediaSourceFactory mediaSources=new DefaultMediaSourceFactory(this).setDataSourceFactory(http);
    DefaultRenderersFactory renderers=new DefaultRenderersFactory(this)
      .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON);
    player=new ExoPlayer.Builder(this,renderers).setMediaSourceFactory(mediaSources).build();
    player.addListener(new Player.Listener(){
     @Override public void onPlayerError(PlaybackException error){runOnUiThread(()->{
      if(!useVlc&&!vlcFallbackAttempted&&currentUrl!=null){
       vlcFallbackAttempted=true;useVlc=true;engineButton.setText("VLC AUTO");
       status.setText("Media3 gagal; mencoba engine VLC…");playWithVlc(currentUrl,currentName==null?"Stream":currentName);
      }else if(!useVlc){status.setText("Media3 gagal: "+msg(error));}
     });}
    });
    video.setPlayer(player);
   }
   Uri uri=Uri.parse(url);
   String lower=url.toLowerCase(Locale.ROOT);
   MediaItem.Builder item= new MediaItem.Builder().setUri(uri);
   if(lower.contains(".m3u8")||lower.contains("format=m3u8"))item.setMimeType(MimeTypes.APPLICATION_M3U8);
   else if(lower.contains(".mpd")||lower.contains("format=mpd"))item.setMimeType(MimeTypes.APPLICATION_MPD);
   player.setMediaItem(item.build());player.prepare();player.play();
   status.setText("Memutar • "+name);
  }catch(Exception e){status.setText("Player gagal: "+msg(e));}
 }
 private void playWithVlc(String url,String name){
  try{
   video.setVisibility(View.GONE);vlcVideo.setVisibility(View.VISIBLE);
   if(player!=null)player.pause();
   if(libVLC==null){ArrayList<String> options=new ArrayList<>();options.add("--network-caching=1500");options.add("--http-reconnect");options.add("--no-drop-late-frames");libVLC=new LibVLC(this,options);}
   if(vlcPlayer==null){vlcPlayer=new MediaPlayer(libVLC);vlcPlayer.attachViews(vlcVideo,null,true,false);}
   Media media=new Media(libVLC,Uri.parse(url));
   media.addOption(":network-caching=1500");
   vlcPlayer.setMedia(media);media.release();vlcPlayer.play();
   status.setText("Memutar dengan VLC • "+name);
  }catch(Exception e){status.setText("Engine VLC gagal: "+msg(e));}
 }
 private String msg(Exception e){return e.getMessage()==null?"Jaringan bermasalah":e.getMessage();}
 @Override public void onBackPressed(){if(episodes){episodes=false;category.setVisibility(View.VISIBLE);search.setVisibility(View.VISIBLE);search.setText("");title.setText("XSTREAM");load("SERIES");}else super.onBackPressed();}
 @Override protected void onStop(){super.onStop();if(player!=null)player.pause();if(vlcPlayer!=null)vlcPlayer.pause();}
 @Override protected void onDestroy(){if(player!=null)player.release();if(vlcPlayer!=null){vlcPlayer.stop();vlcPlayer.detachViews();vlcPlayer.release();}if(libVLC!=null)libVLC.release();worker.shutdownNow();super.onDestroy();}
}