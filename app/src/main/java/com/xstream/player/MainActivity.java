package com.xstream.player;

import android.content.Intent;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.View;
import android.view.MotionEvent;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.BaseAdapter;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ConcurrentHashMap;
import android.widget.EditText;
import android.widget.Spinner;
import android.text.Editable;
import android.text.TextWatcher;
import java.util.LinkedHashSet;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import org.videolan.libvlc.LibVLC;
import org.videolan.libvlc.Media;
import org.videolan.libvlc.MediaPlayer;
import org.videolan.libvlc.util.VLCVideoLayout;
import androidx.media3.ui.PlayerView;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.TrackSelectionDialogBuilder;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.regex.Matcher;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.HashMap;
import java.util.regex.Pattern;

public class MainActivity extends AppCompatActivity {
    private static final int PICK_PLAYLIST = 4101;
    private ExoPlayer player;
    private PlayerView playerView;
    private VLCVideoLayout vlcVideo;
    private LibVLC libVLC;
    private MediaPlayer vlcPlayer;
    private Button engineButton;
    private boolean useVlc = false;
    private boolean vlcFallbackAttempted = false;
    private String currentUrl;
    private String currentTitle;
    private TextView status;
    private LinearLayout root;
    private final ArrayList<Channel> channels = new ArrayList<>();
    private int currentChannel = -1;
    private String playlistName = "Belum ada playlist";
    private boolean browserOpen = false;
    private android.widget.FrameLayout playerStage;
    private View channelDrawer;
    private int aspectMode = 0;
    private TextView gestureOsd;
    private float gestureStartY;
    private float gestureStartBrightness;
    private int gestureStartVolume;
    private int gestureSide;
    private final Handler gestureHandler = new Handler(Looper.getMainLooper());
    private final Handler playerUiHandler = new Handler(Looper.getMainLooper());
    private View playerOverlay;
    private float gestureStartX;
    private boolean gestureMoved;
    private final ExecutorService logoExecutor = Executors.newFixedThreadPool(3);
    private final ConcurrentHashMap<String, Bitmap> logoCache = new ConcurrentHashMap<>();

    private static class Channel {
        final String name, url, group, logo;
        Channel(String name, String url, String group, String logo) {
            this.name = name; this.url = url; this.group = group; this.logo = logo;
        }
        @Override public String toString() {
            return (group.isEmpty() ? "" : "[" + group + "]  ") + name;
        }
    }

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(0xFF080812);
        getWindow().setNavigationBarColor(0xFF080812);
        buildHomeScreen();
        migrateAndLoadSavedPlaylist();
    }


    private android.graphics.drawable.GradientDrawable homeSurface(int a, int b) {
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR, new int[]{a,b});
        d.setCornerRadius(dp(20));
        d.setStroke(dp(1), 0xFF39304F);
        return d;
    }

    private void buildHomeScreen() {
        browserOpen = false;
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(18), dp(16), dp(18), dp(18));
        page.setBackgroundColor(0xFF080812);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView mark = label("X", 0xFFBCA4FF, 30);
        mark.setTypeface(null, 1);
        header.addView(mark);
        LinearLayout brand = new LinearLayout(this);
        brand.setOrientation(LinearLayout.VERTICAL);
        brand.setPadding(dp(8), 0, 0, 0);
        TextView name = label("XSTREAM", 0xFFFFFFFF, 20);
        name.setTypeface(null, 1);
        brand.addView(name);
        brand.addView(label("ENTERTAINMENT HUB", 0xFF9C91B5, 9));
        header.addView(brand, new LinearLayout.LayoutParams(0, -2, 1f));
        Button account = makeButton("+ ACCOUNT");
        account.setOnClickListener(v -> showXtreamDialog());
        header.addView(account);
        page.addView(header);

        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(0, dp(22), 0, dp(18));

        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setPadding(dp(20), dp(20), dp(20), dp(20));
        hero.setBackground(homeSurface(0xFF30234F, 0xFF12101E));
        TextView eyebrow = label("YOUR ENTERTAINMENT, ONE PLACE", 0xFFC9B8FF, 10);
        eyebrow.setTypeface(null, 1);
        hero.addView(eyebrow);
        TextView headline = label("Apa yang ingin kamu tonton?", 0xFFFFFFFF, 25);
        headline.setTypeface(null, 1);
        LinearLayout.LayoutParams h = new LinearLayout.LayoutParams(-1, -2);
        h.topMargin = dp(10);
        hero.addView(headline, h);
        TextView subtitle = label("Live TV, film, dan serial dalam satu aplikasi.", 0xFFB9B2CB, 13);
        LinearLayout.LayoutParams sub = new LinearLayout.LayoutParams(-1, -2);
        sub.topMargin = dp(7);
        hero.addView(subtitle, sub);
        Button live = makeButton("BUKA LIVE TV  →");
        live.setTextSize(13);
        live.setBackground(homeSurface(0xFF8055D9, 0xFF4A35A0));
        live.setOnClickListener(v -> showChannelBrowser());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(48));
        lp.topMargin = dp(18);
        hero.addView(live, lp);
        body.addView(hero);

        TextView heading = label("JELAJAHI", 0xFFFFFFFF, 14);
        heading.setTypeface(null, 1);
        LinearLayout.LayoutParams sh = new LinearLayout.LayoutParams(-1, -2);
        sh.topMargin = dp(24);
        sh.bottomMargin = dp(12);
        body.addView(heading, sh);
        body.addView(homeActionCard("01", "LIVE TV", "Channel, kategori, dan favorit", 0xFF39285F,
                v -> showChannelBrowser()));
        LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(-1, -2);
        gap.topMargin = dp(10);
        body.addView(homeActionCard("02", "FILM & SERIES", "Jelajahi katalog Xtream", 0xFF243D61,
                v -> showXtreamDialog()), gap);
        LinearLayout.LayoutParams gap2 = new LinearLayout.LayoutParams(-1, -2);
        gap2.topMargin = dp(10);
        body.addView(homeActionCard("03", "PLAYLIST & SUMBER", "Kelola playlist M3U / M3U8", 0xFF49304F,
                v -> showPlaylistManager()), gap2);

        LinearLayout source = new LinearLayout(this);
        source.setOrientation(LinearLayout.VERTICAL);
        source.setPadding(dp(16), dp(15), dp(16), dp(15));
        source.setBackground(homeSurface(0xFF171522, 0xFF11101A));
        LinearLayout.LayoutParams sourceLp = new LinearLayout.LayoutParams(-1, -2);
        sourceLp.topMargin = dp(22);
        body.addView(source, sourceLp);
        source.addView(label("SUMBER AKTIF", 0xFF9D91B8, 10));
        source.addView(label(playlistName + "  •  " + channels.size() + " channel", 0xFFFFFFFF, 13));
        source.addView(label("Kelola sumber  →", 0xFFC4A9FF, 12));
        source.setOnClickListener(v -> showPlaylistManager());

        scroll.addView(body);
        page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        setContentView(page);
    }

    private LinearLayout homeActionCard(String number, String title, String detail, int accent,
                                        View.OnClickListener action) {
        LinearLayout card = new LinearLayout(this);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.setBackground(homeSurface(accent, 0xFF151321));
        TextView index = label(number, 0xFFD0BFFF, 18);
        index.setTypeface(null, 1);
        card.addView(index, new LinearLayout.LayoutParams(dp(42), -2));
        LinearLayout text = new LinearLayout(this);
        text.setOrientation(LinearLayout.VERTICAL);
        TextView titleView = label(title, 0xFFFFFFFF, 14);
        titleView.setTypeface(null, 1);
        text.addView(titleView);
        TextView detailView = label(detail, 0xFFB7B0C8, 11);
        LinearLayout.LayoutParams detailLp = new LinearLayout.LayoutParams(-1, -2);
        detailLp.topMargin = dp(4);
        text.addView(detailView, detailLp);
        card.addView(text, new LinearLayout.LayoutParams(0, -2, 1f));
        card.addView(label("›", 0xFFD0BFFF, 28));
        card.setOnClickListener(action);
        return card;
    }

    private void buildPlayerScreen() {
        browserOpen = false;
        boolean landscape = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        playerUiHandler.removeCallbacksAndMessages(null);

        android.widget.FrameLayout stage = new android.widget.FrameLayout(this);
        playerStage = stage;
        channelDrawer = null;
        stage.setBackgroundColor(0xFF000000);

        playerView = new PlayerView(this);
        playerView.setUseController(false);
        playerView.setResizeMode(aspectMode == 0 ? AspectRatioFrameLayout.RESIZE_MODE_FIT
                : aspectMode == 1 ? AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                : AspectRatioFrameLayout.RESIZE_MODE_FILL);
        playerView.setBackgroundColor(0xFF000000);
        if (player != null) playerView.setPlayer(player);
        stage.addView(playerView, new android.widget.FrameLayout.LayoutParams(-1, -1));

        vlcVideo = new VLCVideoLayout(this);
        vlcVideo.setBackgroundColor(0xFF000000);
        vlcVideo.setVisibility(View.GONE);
        stage.addView(vlcVideo, new android.widget.FrameLayout.LayoutParams(-1, -1));
        if (vlcPlayer != null) {
            try {
                vlcPlayer.detachViews();
                vlcPlayer.attachViews(vlcVideo, null, true, false);
            } catch (Exception e) {
                toast("VLC surface gagal dipasang: " + e.getMessage());
            }
        }

        LinearLayout overlay = new LinearLayout(this);
        playerOverlay = overlay;
        overlay.setOrientation(LinearLayout.VERTICAL);
        overlay.setPadding(dp(8), dp(6), dp(8), dp(6));
        overlay.setClickable(false);

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(8), dp(2), dp(4), dp(2));
        top.setBackground(homeSurface(0xC91A1728, 0xC90B0A12));
        String channelName = currentChannel >= 0 && currentChannel < channels.size()
                ? channels.get(currentChannel).name : "XSTREAM • LIVE";
        TextView identity = label(channelName, 0xFFFFFFFF, 13);
        identity.setSingleLine(true);
        identity.setEllipsize(android.text.TextUtils.TruncateAt.END);
        identity.setTypeface(null, 1);
        top.addView(identity, new LinearLayout.LayoutParams(0, -2, 1f));
        if (landscape) {
            Button channelButton = playerControlButton("CHANNEL");
            channelButton.setOnClickListener(v -> togglePlayerChannelDrawer());
            top.addView(channelButton);
        } else {
            Button home = playerControlButton("⌂");
            home.setOnClickListener(v -> buildHomeScreen());
            top.addView(home);
        }
        overlay.addView(top, new LinearLayout.LayoutParams(-1, -2));
        overlay.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1f));

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setPadding(dp(6), dp(5), dp(6), dp(5));
        bottom.setBackground(homeSurface(0xD91A1728, 0xD90B0A12));

        status = label(channelName, 0xFFF1EFF8, 11);
        status.setSingleLine(true);
        status.setEllipsize(android.text.TextUtils.TruncateAt.END);
        status.setPadding(dp(6), dp(2), dp(6), dp(4));
        bottom.addView(status);

        LinearLayout controls = new LinearLayout(this);
        controls.setGravity(Gravity.CENTER);
        Button previous = playerControlButton("‹");
        Button play = playerControlButton(player != null && player.isPlaying() ? "Ⅱ" : "▶");
        Button next = playerControlButton("›");
        previous.setOnClickListener(v -> playRelative(-1));
        play.setOnClickListener(v -> {
            boolean playing = useVlc ? vlcPlayer != null && vlcPlayer.isPlaying()
                    : player != null && player.isPlaying();
            if (!playing) {
                if (useVlc && vlcPlayer != null) vlcPlayer.play();
                else if (player != null) player.play();
                else if (currentChannel >= 0) playChannel(currentChannel);
                else { toast("Pilih channel terlebih dahulu."); return; }
                play.setText("Ⅱ");
            } else {
                if (useVlc && vlcPlayer != null) vlcPlayer.pause();
                else if (player != null) player.pause();
                play.setText("▶");
            }
        });
        next.setOnClickListener(v -> playRelative(1));
        controls.addView(previous);
        controls.addView(play);
        controls.addView(next);
        bottom.addView(controls);

        LinearLayout tools = new LinearLayout(this);
        tools.setGravity(Gravity.CENTER);
        Button audio = playerControlButton("♫");
        Button quality = playerControlButton("HD");
        Button aspect = playerControlButton(aspectMode == 0 ? "AUTO" : aspectMode == 1 ? "ZOOM" : "FILL");
        engineButton = playerControlButton(useVlc ? "VLC" : "M3");
        engineButton.setOnClickListener(v -> togglePlaybackEngine());
        audio.setOnClickListener(v -> showTrackSelection(C.TRACK_TYPE_AUDIO, "Audio"));
        quality.setOnClickListener(v -> showTrackSelection(C.TRACK_TYPE_VIDEO, "Kualitas"));
        aspect.setOnClickListener(v -> {
            aspectMode = (aspectMode + 1) % 3;
            if (playerView != null) {
                int mode = aspectMode == 0 ? AspectRatioFrameLayout.RESIZE_MODE_FIT
                        : aspectMode == 1 ? AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        : AspectRatioFrameLayout.RESIZE_MODE_FILL;
                playerView.setResizeMode(mode);
            }
            aspect.setText(aspectMode == 0 ? "AUTO" : aspectMode == 1 ? "ZOOM" : "FILL");
        });
        tools.addView(audio);
        tools.addView(quality);
        tools.addView(aspect);
        tools.addView(engineButton);
        bottom.addView(tools);
        overlay.addView(bottom, new LinearLayout.LayoutParams(-1, -2));

        View gestureLayer = new View(this);
        gestureLayer.setBackgroundColor(0x00000000);
        gestureLayer.setOnTouchListener((view, event) -> handlePlayerGesture(view, event));
        stage.addView(gestureLayer, new android.widget.FrameLayout.LayoutParams(-1, -1));
        stage.addView(overlay, new android.widget.FrameLayout.LayoutParams(-1, -1));

        gestureOsd = label("", 0xFFFFFFFF, 14);
        gestureOsd.setGravity(Gravity.CENTER);
        gestureOsd.setPadding(dp(14), dp(9), dp(14), dp(9));
        gestureOsd.setBackground(homeSurface(0xE52B2540, 0xE5161422));
        gestureOsd.setVisibility(View.GONE);
        gestureOsd.setClickable(false);
        stage.addView(gestureOsd, new android.widget.FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        if (landscape) {
            root.addView(stage, new LinearLayout.LayoutParams(-1, -1));
            playerUiHandler.postDelayed(() -> {
                if (playerOverlay != null) playerOverlay.setVisibility(View.GONE);
            }, 3500);
        } else {
            int videoHeight = (int) (getResources().getDisplayMetrics().heightPixels * 0.40f);
            root.addView(stage, new LinearLayout.LayoutParams(-1, Math.max(dp(190), videoHeight)));
            LinearLayout channelArea = new LinearLayout(this);
            channelArea.setOrientation(LinearLayout.VERTICAL);
            channelArea.setPadding(dp(9), dp(6), dp(9), dp(4));
            channelArea.setBackgroundColor(0xFF090812);

            TextView heading = label("CHANNEL", 0xFFFFFFFF, 12);
            heading.setTypeface(null, 1);
            channelArea.addView(heading);

            android.widget.HorizontalScrollView groupScroll = new android.widget.HorizontalScrollView(this);
            groupScroll.setHorizontalScrollBarEnabled(false);
            LinearLayout groupRow = new LinearLayout(this);
            groupRow.setGravity(Gravity.CENTER_VERTICAL);
            LinkedHashSet<String> groupSet = new LinkedHashSet<>();
            groupSet.add("SEMUA");
            for (Channel channel : channels) {
                if (channel.group != null && !channel.group.trim().isEmpty())
                    groupSet.add(channel.group.trim());
            }
            final String[] selectedGroup = {"SEMUA"};
            ArrayList<Integer> visibleChannels = new ArrayList<>();
            android.widget.GridView grid = new android.widget.GridView(this);
            grid.setNumColumns(2);
            grid.setVerticalSpacing(dp(5));
            grid.setHorizontalSpacing(dp(5));
            grid.setStretchMode(android.widget.GridView.STRETCH_COLUMN_WIDTH);
            ArrayAdapter<String> channelAdapter = new ArrayAdapter<String>(this,
                    android.R.layout.simple_list_item_1, new ArrayList<String>()) {
                @Override public View getView(int position, View convertView, android.view.ViewGroup parent) {
                    TextView row = (TextView) super.getView(position, convertView, parent);
                    row.setTextColor(visibleChannels.get(position) == currentChannel ? 0xFFD5C2FF : 0xFFF3F0FA);
                    row.setTextSize(12);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(dp(10), dp(8), dp(6), dp(8));
                    row.setBackground(homeSurface(0xFF211B35, 0xFF12101B));
                    return row;
                }
            };
            grid.setAdapter(channelAdapter);
            Runnable filterChannels = () -> {
                visibleChannels.clear();
                channelAdapter.clear();
                for (int i = 0; i < channels.size(); i++) {
                    Channel channel = channels.get(i);
                    if ("SEMUA".equals(selectedGroup[0])
                            || selectedGroup[0].equalsIgnoreCase(channel.group)) {
                        visibleChannels.add(i);
                        channelAdapter.add(channel.name);
                    }
                }
                channelAdapter.notifyDataSetChanged();
            };
            for (String group : groupSet) {
                Button chip = playerControlButton(group);
                chip.setTextSize(10);
                chip.setOnClickListener(v -> {
                    selectedGroup[0] = group;
                    filterChannels.run();
                    for (int i = 0; i < groupRow.getChildCount(); i++)
                        groupRow.getChildAt(i).setAlpha(groupRow.getChildAt(i) == chip ? 1f : 0.62f);
                });
                groupRow.addView(chip, new LinearLayout.LayoutParams(-2, dp(32)));
            }
            groupScroll.addView(groupRow);
            LinearLayout.LayoutParams groupLp = new LinearLayout.LayoutParams(-1, dp(36));
            groupLp.topMargin = dp(4);
            channelArea.addView(groupScroll, groupLp);
            grid.setOnItemClickListener((parent, view, position, id) -> {
                int index = visibleChannels.get(position);
                playChannel(index);
                if (status != null) status.setText(channels.get(index).name);
                channelAdapter.notifyDataSetChanged();
            });
            channelArea.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1f));
            filterChannels.run();
            root.addView(channelArea, new LinearLayout.LayoutParams(-1, 0, 1f));
        }
        setContentView(root);
    }

    private boolean handlePlayerGesture(View view, MotionEvent event) {
        AudioManager audio = (AudioManager) getSystemService(AUDIO_SERVICE);
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                gestureStartY = event.getY();
                gestureStartX = event.getX();
                gestureMoved = false;
                gestureSide = event.getX() < view.getWidth() / 2f ? 0 : 1;
                gestureStartVolume = audio.getStreamVolume(AudioManager.STREAM_MUSIC);
                float current = getWindow().getAttributes().screenBrightness;
                gestureStartBrightness = current < 0f ? 0.5f : current;
                return true;
            case MotionEvent.ACTION_MOVE:
                float moveY = gestureStartY - event.getY();
                float moveX = gestureStartX - event.getX();
                if (Math.abs(moveY) > dp(10) || Math.abs(moveX) > dp(10)) gestureMoved = true;
                if (Math.abs(moveY) <= dp(10)) return true;
                float delta = moveY / Math.max(1f, view.getHeight());
                if (gestureSide == 0) {
                    float brightness = Math.max(0.05f, Math.min(1f, gestureStartBrightness + delta));
                    android.view.WindowManager.LayoutParams attrs = getWindow().getAttributes();
                    attrs.screenBrightness = brightness;
                    getWindow().setAttributes(attrs);
                    showGestureOsd("☼  Kecerahan  " + Math.round(brightness * 100) + "%");
                } else {
                    int max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                    int volume = Math.max(0, Math.min(max,
                            gestureStartVolume + Math.round(delta * max)));
                    audio.setStreamVolume(AudioManager.STREAM_MUSIC, volume, 0);
                    showGestureOsd("♫  Volume  " + Math.round(volume * 100f / Math.max(1, max)) + "%");
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (!gestureMoved && getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE
                        && playerOverlay != null) {
                    if (playerOverlay.getVisibility() == View.VISIBLE) {
                        playerOverlay.setVisibility(View.GONE);
                    } else {
                        playerOverlay.setVisibility(View.VISIBLE);
                        playerUiHandler.removeCallbacksAndMessages(null);
                        playerUiHandler.postDelayed(() -> {
                            if (playerOverlay != null) playerOverlay.setVisibility(View.GONE);
                        }, 3500);
                    }
                }
                gestureHandler.postDelayed(() -> {
                    if (gestureOsd != null) gestureOsd.setVisibility(View.GONE);
                }, 850);
                return true;
            case MotionEvent.ACTION_CANCEL:
                return true;
            default:
                return true;
        }
    }

    private void showGestureOsd(String message) {
        if (gestureOsd == null) return;
        gestureOsd.setText(message);
        gestureOsd.setVisibility(View.VISIBLE);
        gestureHandler.removeCallbacksAndMessages(null);
    }

    private void togglePlayerChannelDrawer() {
        if (playerStage == null) return;
        if (channelDrawer != null) {
            playerStage.removeView(channelDrawer);
            channelDrawer = null;
            return;
        }
        if (channels.isEmpty()) {
            toast("Impor playlist terlebih dahulu.");
            return;
        }

        boolean landscape = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(12), dp(12), dp(12), dp(12));
        panel.setBackground(homeSurface(0xF21A1728, 0xF20B0A12));
        panel.setElevation(dp(18));

        LinearLayout heading = new LinearLayout(this);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = label("DAFTAR CHANNEL", 0xFFFFFFFF, 15);
        title.setTypeface(null, 1);
        heading.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
        Button close = makeButton("✕");
        close.setOnClickListener(v -> {
            if (playerStage != null && channelDrawer != null) playerStage.removeView(channelDrawer);
            channelDrawer = null;
        });
        heading.addView(close);
        panel.addView(heading);

        EditText search = new EditText(this);
        search.setSingleLine(true);
        search.setHint("Cari channel...");
        search.setHintTextColor(0xFFAAA3BC);
        search.setTextColor(0xFFFFFFFF);
        search.setTextSize(14);
        search.setPadding(dp(12), 0, dp(12), 0);
        search.setBackground(homeSurface(0xFF302844, 0xFF1B1728));
        LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(-1, dp(46));
        searchParams.topMargin = dp(8);
        panel.addView(search, searchParams);

        LinkedHashSet<String> groupSet = new LinkedHashSet<>();
        groupSet.add("Semua kategori");
        for (Channel channel : channels) if (!channel.group.trim().isEmpty()) groupSet.add(channel.group.trim());
        ArrayList<String> groups = new ArrayList<>(groupSet);
        final String[] selected = {"Semua kategori"};
        Spinner category = new Spinner(this);
        category.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, groups));
        LinearLayout.LayoutParams categoryParams = new LinearLayout.LayoutParams(-1, dp(42));
        categoryParams.topMargin = dp(5);
        panel.addView(category, categoryParams);

        ListView list = new ListView(this);
        list.setDivider(new android.graphics.drawable.ColorDrawable(0xFF39314B));
        list.setDividerHeight(1);
        ArrayList<Integer> visible = new ArrayList<>();
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, new ArrayList<>()) {
            @Override public View getView(int position, View convertView, android.view.ViewGroup parent) {
                TextView row = (TextView) super.getView(position, convertView, parent);
                int index = visible.get(position);
                row.setText((index == currentChannel ? "▶  " : "") + channels.get(index).name
                        + (channels.get(index).group.isEmpty() ? "" : "  •  " + channels.get(index).group));
                row.setTextColor(index == currentChannel ? 0xFFC7A8FF : 0xFFF3F0FA);
                row.setTextSize(13);
                row.setPadding(dp(12), dp(12), dp(8), dp(12));
                row.setBackgroundColor(index == currentChannel ? 0xFF302448 : 0x00101010);
                return row;
            }
        };
        list.setAdapter(adapter);
        Runnable refresh = () -> {
            String query = search.getText().toString().trim().toLowerCase(java.util.Locale.ROOT);
            visible.clear();
            adapter.clear();
            for (int i = 0; i < channels.size(); i++) {
                Channel channel = channels.get(i);
                boolean groupMatch = selected[0].equals("Semua kategori") || channel.group.equalsIgnoreCase(selected[0]);
                boolean textMatch = channel.name.toLowerCase(java.util.Locale.ROOT).contains(query)
                        || channel.group.toLowerCase(java.util.Locale.ROOT).contains(query);
                if (groupMatch && textMatch) {
                    visible.add(i);
                    adapter.add(channel.name);
                }
            }
            adapter.notifyDataSetChanged();
        };
        category.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            public void onItemSelected(android.widget.AdapterView<?> p, View v, int position, long id) {
                selected[0] = groups.get(position);
                refresh.run();
            }
            public void onNothingSelected(android.widget.AdapterView<?> p) {}
        });
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) { refresh.run(); }
            public void afterTextChanged(Editable e) {}
        });
        list.setOnItemClickListener((parent, view, position, id) -> {
            int index = visible.get(position);
            playChannel(index);
            if (status != null) status.setText(channels.get(index).name);
            if (playerStage != null && channelDrawer != null) playerStage.removeView(channelDrawer);
            channelDrawer = null;
        });
        panel.addView(list, new LinearLayout.LayoutParams(-1, 0, 1f));
        refresh.run();

        android.widget.FrameLayout.LayoutParams drawerParams = new android.widget.FrameLayout.LayoutParams(
                landscape ? dp(390) : -1, -1, Gravity.START);
        if (!landscape) {
            drawerParams.width = (int) (getResources().getDisplayMetrics().widthPixels * 0.88f);
        }
        channelDrawer = panel;
        playerStage.addView(panel, drawerParams);
    }

    private Button playerControlButton(String symbol) {
        Button button = makeButton(symbol);
        button.setTextSize(13);
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setMinHeight(dp(34));
        button.setMinimumHeight(dp(34));
        button.setPadding(dp(3), 0, dp(3), 0);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(36), 1f);
        params.setMargins(dp(2), 0, dp(2), 0);
        button.setLayoutParams(params);
        return button;
    }

    private void showTrackSelection(int trackType, String title) {
        if (useVlc || player == null) {
            toast(useVlc ? "Pilihan track tersedia saat memakai Media3." : "Putar channel terlebih dahulu.");
            return;
        }
        try {
            new TrackSelectionDialogBuilder(this, title, player, trackType).build().show();
        } catch (Exception e) {
            toast("Pilihan track belum tersedia untuk channel ini.");
        }
    }

    private void showChannelBrowser() {
        browserOpen = true;
        boolean landscape = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(0xFF080812);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(16), dp(12), dp(16), dp(10));
        Button back = makeButton("<");
        back.setOnClickListener(v -> buildHomeScreen());
        header.addView(back);
        TextView title = label("LIVE TV", 0xFFFFFFFF, 19);
        title.setTypeface(null, 1);
        title.setPadding(12, 0, 0, 0);
        header.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
        Button xtream = makeButton("XTREAM");
        xtream.setOnClickListener(v -> showXtreamDialog());
        header.addView(xtream);
        Button manage = makeButton("PLAYLIST");
        manage.setOnClickListener(v -> showPlaylistManager());
        header.addView(manage);
        Button add = makeButton("＋ M3U");
        add.setOnClickListener(v -> choosePlaylist());
        header.addView(add);
        page.addView(header);

        TextView source = label(playlistName + "   /   " + channels.size() + " CHANNELS", 0xFFD2C5F5, 11);
        source.setPadding(dp(16), dp(9), dp(16), dp(9));
        source.setBackground(homeSurface(0xFF211B35, 0xFF12101D));
        page.addView(source);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(landscape ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        content.setPadding(8, 0, 8, 8);

        if (channels.isEmpty()) {
            TextView empty = label("Belum ada channel. Tekan ＋ PLAYLIST untuk mengimpor file M3U/M3U8.", 0xFFE4E0F0, 14);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(24, 24, 24, 24);
            content.addView(empty, new LinearLayout.LayoutParams(-1, 0, 1f));
            page.addView(content, new LinearLayout.LayoutParams(-1, 0, 1f));
            setContentView(page);
            return;
        }

        LinkedHashSet<String> groupSet = new LinkedHashSet<>();
        groupSet.add("Semua kategori");
        for (Channel ch : channels) {
            if (!ch.group.trim().isEmpty()) groupSet.add(ch.group.trim());
        }
        ArrayList<String> groups = new ArrayList<>(groupSet);
        final String[] selectedGroup = new String[]{"Semua kategori"};

        EditText search = new EditText(this);
        search.setSingleLine(true);
        search.setHint("Cari nama channel...");
        search.setHintTextColor(0xFF888397);
        search.setTextColor(0xFFFFFFFF);
        search.setTextSize(14);
        search.setPadding(dp(16), dp(4), dp(16), dp(4));
        search.setBackground(homeSurface(0xFF211B35, 0xFF151321));

        final ArrayList<Integer> visible = new ArrayList<>();
        final BaseAdapter adapter = new BaseAdapter() {
            @Override public int getCount() { return visible.size(); }
            @Override public Object getItem(int position) { return channels.get(visible.get(position)); }
            @Override public long getItemId(int position) { return visible.get(position); }
            @Override public View getView(int position, View convertView, android.view.ViewGroup parent) {
                LinearLayout row;
                ImageView logo;
                TextView name;
                if (convertView instanceof LinearLayout) {
                    row = (LinearLayout) convertView;
                    logo = (ImageView) row.getChildAt(0);
                    name = (TextView) row.getChildAt(1);
                } else {
                    row = new LinearLayout(MainActivity.this);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(dp(12), landscape ? dp(6) : dp(9), dp(10), landscape ? dp(6) : dp(9));
                    row.setBackground(homeSurface(0xFF211B35, 0xFF12101B));
                    logo = new ImageView(MainActivity.this);
                    logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    row.addView(logo, new LinearLayout.LayoutParams(dp(38), dp(38)));
                    name = new TextView(MainActivity.this);
                    name.setTextSize(14);
                    name.setTypeface(null, android.graphics.Typeface.BOLD);
                    name.setPadding(12, 0, 4, 0);
                    row.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
                }
                Channel channel = channels.get(visible.get(position));
                name.setText((visible.get(position) == currentChannel ? "▶  " : "") + channel.name
                        + (channel.group.isEmpty() ? "" : "   •   " + channel.group));
                name.setTextColor(visible.get(position) == currentChannel ? 0xFFBCA4FF : 0xFFF1EFF8);
                logo.setImageDrawable(null);
                logo.setBackground(homeSurface(0xFF393052, 0xFF211B31));
                logo.setTag(channel.logo);
                Bitmap cached = channel.logo.isEmpty() ? null : logoCache.get(channel.logo);
                if (cached != null) {
                    logo.setImageBitmap(cached);
                } else if (!channel.logo.isEmpty()) {
                    final ImageView target = logo;
                    final String logoUrl = channel.logo;
                    logoExecutor.execute(() -> {
                        Bitmap bitmap = downloadLogo(logoUrl);
                        if (bitmap != null) {
                            logoCache.putIfAbsent(logoUrl, bitmap);
                            Bitmap ready = logoCache.get(logoUrl);
                            runOnUiThread(() -> {
                                if (logoUrl.equals(target.getTag())) {
                                    target.setImageBitmap(ready);
                                }
                            });
                        }
                    });
                }
                return row;
            }
        };

        ListView channelList = new ListView(this);
        channelList.setBackgroundColor(0xFF11101B);
        channelList.setDivider(new android.graphics.drawable.ColorDrawable(0xFF302A42));
        channelList.setDividerHeight(1);
        channelList.setAdapter(adapter);

        Runnable refresh = () -> {
            visible.clear();
            String query = search.getText().toString().trim().toLowerCase(java.util.Locale.ROOT);
            for (int i = 0; i < channels.size(); i++) {
                Channel ch = channels.get(i);
                boolean groupMatch = selectedGroup[0].equals("Semua kategori")
                        || ch.group.equalsIgnoreCase(selectedGroup[0]);
                boolean textMatch = ch.name.toLowerCase(java.util.Locale.ROOT).contains(query)
                        || ch.group.toLowerCase(java.util.Locale.ROOT).contains(query);
                if (groupMatch && textMatch) {
                    visible.add(i);
                }
            }
            adapter.notifyDataSetChanged();
        };

        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int st, int count, int after) {}
            public void onTextChanged(CharSequence s, int st, int before, int count) { refresh.run(); }
            public void afterTextChanged(Editable e) {}
        });
        channelList.setOnItemClickListener((parent, view, position, id) -> {
            int selectedIndex = visible.get(position);
            currentChannel = selectedIndex;
            buildPlayerScreen();
            playChannel(selectedIndex);
        });

        if (landscape) {
            LinearLayout groupPanel = new LinearLayout(this);
            groupPanel.setOrientation(LinearLayout.VERTICAL);
            groupPanel.setPadding(0, 0, dp(10), 0);
            groupPanel.setBackground(homeSurface(0xFF1B1729, 0xFF100F18));
            TextView groupHeading = label("KATEGORI", 0xFFBCA4FF, 12);
            groupHeading.setTypeface(null, 1);
            groupHeading.setPadding(dp(14), dp(12), dp(8), dp(12));
            groupPanel.addView(groupHeading);

            ListView groupList = new ListView(this);
            groupList.setBackgroundColor(0xFF11101B);
            groupList.setDivider(new android.graphics.drawable.ColorDrawable(0xFF302A42));
            groupList.setDividerHeight(1);
            ArrayAdapter<String> groupAdapter = new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, groups) {
                @Override public View getView(int position, View convertView, android.view.ViewGroup parent) {
                    TextView row = (TextView) super.getView(position, convertView, parent);
                    row.setTextColor(groups.get(position).equals(selectedGroup[0]) ? 0xFFBCA4FF : 0xFFECEAF4);
                    row.setTextSize(13);
                    row.setPadding(12, 12, 8, 12);
                    return row;
                }
            };
            groupList.setAdapter(groupAdapter);
            groupList.setOnItemClickListener((parent, view, position, id) -> {
                selectedGroup[0] = groups.get(position);
                groupAdapter.notifyDataSetChanged();
                refresh.run();
            });
            groupPanel.addView(groupList, new LinearLayout.LayoutParams(-1, 0, 1f));
            content.addView(groupPanel, new LinearLayout.LayoutParams(0, -1, 0.28f));

            LinearLayout channelPanel = new LinearLayout(this);
            channelPanel.setOrientation(LinearLayout.VERTICAL);
            channelPanel.setPadding(dp(8), 0, 0, 0);
            channelPanel.addView(search, new LinearLayout.LayoutParams(-1, dp(48)));
            channelPanel.addView(channelList, new LinearLayout.LayoutParams(-1, 0, 1f));
            content.addView(channelPanel, new LinearLayout.LayoutParams(0, -1, 0.72f));
        } else {
            content.setOrientation(LinearLayout.VERTICAL);
            content.addView(search, new LinearLayout.LayoutParams(-1, dp(48)));
            Spinner category = new Spinner(this);
            category.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, groups));
            category.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
                public void onItemSelected(android.widget.AdapterView<?> p, View v, int pos, long id) {
                    selectedGroup[0] = groups.get(pos);
                    refresh.run();
                }
                public void onNothingSelected(android.widget.AdapterView<?> p) {}
            });
            content.addView(category, new LinearLayout.LayoutParams(-1, 44));
            content.addView(channelList, new LinearLayout.LayoutParams(-1, 0, 1f));
        }

        page.addView(content, new LinearLayout.LayoutParams(-1, 0, 1f));
        refresh.run();
        setContentView(page);
    }

    @Override public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (browserOpen) showChannelBrowser();
        else buildPlayerScreen();
    }

    private void showXtreamDialog() {
        try {
            ArrayList<XtreamAccountStore.SavedAccount> saved = XtreamAccountStore.load(this);
            if (saved.isEmpty()) {
                showAddXtreamAccountDialog();
                return;
            }
            String[] choices = new String[saved.size() + 2];
            for (int i = 0; i < saved.size(); i++) choices[i] = saved.get(i).label();
            choices[saved.size()] = "＋ Tambah akun Xtream";
            choices[saved.size() + 1] = "Kelola / hapus akun";
            new AlertDialog.Builder(this).setTitle("Akun Xtream tersimpan")
                    .setItems(choices, (dialog, which) -> {
                        if (which == saved.size()) {
                            showAddXtreamAccountDialog();
                        } else if (which == saved.size() + 1) {
                            showDeleteXtreamAccountDialog(saved);
                        } else {
                            XtreamAccountStore.SavedAccount account = saved.get(which);
                            connectXtream(account.server, account.username, account.password);
                        }
                    }).setNegativeButton("Tutup", null).show();
        } catch (Exception e) {
            String reason = e.getMessage() == null ? "Data terenkripsi tidak dapat dibaca." : e.getMessage();
            new AlertDialog.Builder(this)
                    .setTitle("Data akun Xtream bermasalah")
                    .setMessage(reason + "\\n\\nKredensial lama tidak akan dihapus tanpa persetujuan. Kamu bisa mencoba login manual atau mereset data akun tersimpan.")
                    .setNegativeButton("LOGIN MANUAL", (dialog, which) -> showAddXtreamAccountDialog())
                    .setPositiveButton("RESET DATA AKUN", (dialog, which) -> {
                        new AlertDialog.Builder(this)
                                .setTitle("Konfirmasi reset")
                                .setMessage("Semua akun Xtream yang tersimpan di perangkat akan dihapus. Lanjutkan?")
                                .setNegativeButton("BATAL", null)
                                .setPositiveButton("RESET", (confirm, result) -> {
                                    try {
                                        XtreamAccountStore.reset(this);
                                        toast("Data akun tersimpan telah direset.");
                                        showAddXtreamAccountDialog();
                                    } catch (Exception resetError) {
                                        toast("Reset gagal: " + resetError.getMessage());
                                    }
                                }).show();
                    }).show();
        }
    }

    private void showDeleteXtreamAccountDialog(ArrayList<XtreamAccountStore.SavedAccount> saved) {
        if (saved == null || saved.isEmpty()) {
            toast("Belum ada akun tersimpan.");
            return;
        }
        String[] labels = new String[saved.size()];
        for (int i = 0; i < saved.size(); i++) labels[i] = saved.get(i).label();
        new AlertDialog.Builder(this).setTitle("Hapus akun tersimpan")
                .setItems(labels, (dialog, which) -> {
                    XtreamAccountStore.SavedAccount selected = saved.get(which);
                    new AlertDialog.Builder(this)
                            .setTitle("Hapus akun ini?")
                            .setMessage(selected.label() + "\\nKredensial terenkripsi akun ini akan dihapus dari perangkat.")
                            .setNegativeButton("BATAL", null)
                            .setPositiveButton("HAPUS", (confirm, result) -> {
                                try {
                                    XtreamAccountStore.remove(this, selected.server, selected.username);
                                    toast("Akun tersimpan dihapus.");
                                } catch (Exception e) {
                                    toast("Gagal menghapus akun: " + e.getMessage());
                                }
                            }).show();
                }).setNegativeButton("Kembali", null).show();
    }

    private void showAddXtreamAccountDialog() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(8), dp(20), 0);
        EditText hostInput = new EditText(this);
        hostInput.setSingleLine(true);
        hostInput.setHint("Server URL, contoh: http://server:port");
        EditText userInput = new EditText(this);
        userInput.setSingleLine(true);
        userInput.setHint("Username");
        EditText passInput = new EditText(this);
        passInput.setSingleLine(true);
        passInput.setHint("Password");
        passInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        form.addView(hostInput);
        form.addView(userInput);
        form.addView(passInput);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Tambah Xtream Codes")
                .setView(form).setNegativeButton("BATAL", null).setPositiveButton("SAMBUNGKAN", null).create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String host = hostInput.getText().toString().trim();
            String username = userInput.getText().toString().trim();
            String password = passInput.getText().toString();
            if (host.isEmpty() || username.isEmpty() || password.isEmpty()) {
                toast("Server, username, dan password harus diisi.");
                return;
            }
            dialog.dismiss();
            connectXtream(host, username, password);
        }));
        dialog.show();
    }

    private void connectXtream(String rawHost, String username, String password) {
        String host = rawHost.trim();
        if (!host.matches("(?i)^https?://.*")) host = "http://" + host;
        while (host.endsWith("/")) host = host.substring(0, host.length() - 1);
        final String server = host;
        final ProgressDialog progress = new ProgressDialog(this);
        progress.setMessage("Menghubungkan dan mengambil daftar channel...");
        progress.setCancelable(false);
        progress.show();
        logoExecutor.execute(() -> {
            try {
                String credentials = "username=" + URLEncoder.encode(username, "UTF-8")
                        + "&password=" + URLEncoder.encode(password, "UTF-8");
                JSONObject account = requestXtreamJson(server + "/player_api.php?" + credentials);
                JSONObject userInfo = account.optJSONObject("user_info");
                if (userInfo == null || userInfo.optInt("auth", 0) != 1) {
                    throw new Exception("Login ditolak server. Periksa URL dan data akun.");
                }
                HashMap<String, String> categoryNames = new HashMap<>();
                try {
                    JSONArray categories = requestXtreamArray(server + "/player_api.php?" + credentials + "&action=get_live_categories");
                    for (int i = 0; i < categories.length(); i++) {
                        JSONObject category = categories.optJSONObject(i);
                        if (category != null) categoryNames.put(category.optString("category_id"),
                                category.optString("category_name", "Live TV"));
                    }
                } catch (Exception ignored) {}
                JSONArray streams = requestXtreamArray(server + "/player_api.php?" + credentials + "&action=get_live_streams");
                ArrayList<Channel> loaded = new ArrayList<>();
                for (int i = 0; i < streams.length(); i++) {
                    JSONObject stream = streams.optJSONObject(i);
                    if (stream == null) continue;
                    String id = stream.optString("stream_id", "");
                    if (id.isEmpty()) continue;
                    String ext = stream.optString("container_extension", "ts");
                    if (ext.trim().isEmpty()) ext = "ts";
                    String name = stream.optString("name", "Channel " + (loaded.size() + 1));
                    String group = categoryNames.getOrDefault(stream.optString("category_id", ""), "Live TV");
                    String logo = stream.optString("stream_icon", "");
                    String streamUrl = server + "/live/" + URLEncoder.encode(username, "UTF-8").replace("+", "%20")
                            + "/" + URLEncoder.encode(password, "UTF-8").replace("+", "%20") + "/" + id + "." + ext;
                    loaded.add(new Channel(name, streamUrl, group, logo));
                }
                if (loaded.isEmpty()) throw new Exception("Akun terhubung, tetapi daftar live TV kosong.");
                String accountSaveWarning = null;
                try {
                    XtreamAccountStore.save(MainActivity.this, server, username, password);
                } catch (Exception storageError) {
                    accountSaveWarning = storageError.getMessage() == null
                            ? "Akun tidak dapat disimpan untuk penggunaan berikutnya."
                            : "Akun terhubung, tetapi gagal disimpan: " + storageError.getMessage();
                }
                final String saveWarning = accountSaveWarning;
                runOnUiThread(() -> {
                    progress.dismiss();
                    playlistName = "Xtream • " + username;
                    toast(saveWarning == null ? "Xtream berhasil terhubung."
                            : "Xtream berhasil terhubung. " + saveWarning);
                    Intent catalog = new Intent(MainActivity.this, XtreamCatalogActivity.class);
                    catalog.putExtra("server", server);
                    catalog.putExtra("username", username);
                    catalog.putExtra("password", password);
                    startActivity(catalog);
                });
            } catch (Exception e) {
                String message = e.getMessage() == null ? "Tidak dapat menghubungi server." : e.getMessage();
                runOnUiThread(() -> {
                    progress.dismiss();
                    toast("Xtream gagal: " + message);
                });
            }
        });
    }

    private JSONObject requestXtreamJson(String address) throws Exception {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(address).openConnection();
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(20000);
            connection.setRequestProperty("User-Agent", "XStream/1.0");
            int code = connection.getResponseCode();
            if (code < 200 || code >= 300) throw new Exception("HTTP " + code);
            try (InputStream input = connection.getInputStream();
                 BufferedReader reader = new BufferedReader(new InputStreamReader(input, "UTF-8"))) {
                StringBuilder body = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) body.append(line);
                return new JSONObject(body.toString());
            }
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private JSONArray requestXtreamArray(String address) throws Exception {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(address).openConnection();
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(30000);
            connection.setRequestProperty("User-Agent", "XStream/1.0");
            int code = connection.getResponseCode();
            if (code < 200 || code >= 300) throw new Exception("HTTP " + code);
            try (InputStream input = connection.getInputStream();
                 BufferedReader reader = new BufferedReader(new InputStreamReader(input, "UTF-8"))) {
                StringBuilder body = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) body.append(line);
                return new JSONArray(body.toString());
            }
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private void choosePlaylist() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"audio/x-mpegurl", "application/vnd.apple.mpegurl", "text/plain", "application/octet-stream"});
        startActivityForResult(intent, PICK_PLAYLIST);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_PLAYLIST && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception ignored) {}
            rememberPlaylist(uri);
            loadM3u(uri, true);
        }
    }


    private JSONArray readSavedPlaylists() {
        String raw = getPreferences(MODE_PRIVATE).getString("playlists_json", "[]");
        try { return new JSONArray(raw); } catch (Exception e) { return new JSONArray(); }
    }

    private void writeSavedPlaylists(JSONArray entries) {
        getPreferences(MODE_PRIVATE).edit().putString("playlists_json", entries.toString()).apply();
    }

    private void rememberPlaylist(Uri uri) {
        if (uri == null) return;
        JSONArray old = readSavedPlaylists();
        JSONArray updated = new JSONArray();
        boolean found = false;
        String uriText = uri.toString();
        String display = getDisplayName(uri);
        for (int i = 0; i < old.length(); i++) {
            JSONObject item = old.optJSONObject(i);
            if (item == null) continue;
            String savedUri = item.optString("uri", "");
            if (savedUri.equals(uriText)) {
                found = true;
                try { updated.put(new JSONObject().put("uri", uriText).put("name", display)); }
                catch (Exception ignored) {}
            } else updated.put(item);
        }
        if (!found) {
            try { updated.put(new JSONObject().put("uri", uriText).put("name", display)); }
            catch (Exception ignored) {}
        }
        writeSavedPlaylists(updated);
    }

    private void migrateAndLoadSavedPlaylist() {
        android.content.SharedPreferences prefs = getPreferences(MODE_PRIVATE);
        JSONArray entries = readSavedPlaylists();
        String legacy = prefs.getString("playlist_uri", null);
        if (entries.length() == 0 && legacy != null) {
            try {
                Uri uri = Uri.parse(legacy);
                entries.put(new JSONObject().put("uri", legacy).put("name", getDisplayName(uri)));
                writeSavedPlaylists(entries);
            } catch (Exception ignored) {}
        }
        String active = prefs.getString("active_playlist_uri", legacy);
        if (active != null) {
            try { loadM3u(Uri.parse(active), false); }
            catch (Exception e) { toast("Playlist terakhir tidak dapat dibuka. Pilih playlist lain."); }
        }
    }

    private void showPlaylistManager() {
        JSONArray entries = readSavedPlaylists();
        ArrayList<String> labels = new ArrayList<>();
        ArrayList<String> uris = new ArrayList<>();
        String active = getPreferences(MODE_PRIVATE).getString("active_playlist_uri", "");
        for (int i = 0; i < entries.length(); i++) {
            JSONObject item = entries.optJSONObject(i);
            if (item == null) continue;
            String uri = item.optString("uri", "");
            if (uri.isEmpty()) continue;
            String name = item.optString("name", "Playlist lokal");
            labels.add((uri.equals(active) ? "✓  " : "") + name);
            uris.add(uri);
        }
        String[] actions = new String[labels.size() + 2];
        for (int i = 0; i < labels.size(); i++) actions[i] = labels.get(i);
        actions[labels.size()] = "＋ Tambah playlist M3U/M3U8";
        actions[labels.size() + 1] = "Hapus playlist tersimpan";
        new AlertDialog.Builder(this).setTitle("Playlist lokal")
                .setItems(actions, (dialog, which) -> {
                    if (which < uris.size()) loadM3u(Uri.parse(uris.get(which)), true);
                    else if (which == uris.size()) choosePlaylist();
                    else showDeletePlaylistDialog(uris, labels);
                }).setNegativeButton("Tutup", null).show();
    }

    private void showDeletePlaylistDialog(ArrayList<String> uris, ArrayList<String> labels) {
        if (uris.isEmpty()) { toast("Belum ada playlist tersimpan."); return; }
        new AlertDialog.Builder(this).setTitle("Pilih playlist untuk dihapus")
                .setItems(labels.toArray(new String[0]), (dialog, which) -> {
                    String removed = uris.get(which);
                    JSONArray old = readSavedPlaylists();
                    JSONArray kept = new JSONArray();
                    for (int i = 0; i < old.length(); i++) {
                        JSONObject item = old.optJSONObject(i);
                        if (item != null && !removed.equals(item.optString("uri", ""))) kept.put(item);
                    }
                    writeSavedPlaylists(kept);
                    String activeUri = getPreferences(MODE_PRIVATE).getString("active_playlist_uri", "");
                    if (removed.equals(activeUri)) {
                        getPreferences(MODE_PRIVATE).edit().remove("active_playlist_uri")
                                .remove("playlist_uri").apply();
                        channels.clear();
                        currentChannel = -1;
                        playlistName = "Belum ada playlist";
                        if (player != null) { player.stop(); player.clearMediaItems(); }
                        if (browserOpen) showChannelBrowser(); else buildPlayerScreen();
                    }
                    toast("Playlist dihapus dari daftar XStream. File asli tidak diubah.");
                }).setNegativeButton("Batal", null).show();
    }

    private void loadM3u(Uri uri, boolean showBrowser) {
        ArrayList<Channel> parsed = new ArrayList<>();
        String pendingName = null, pendingGroup = "", pendingLogo = "";
        Pattern attr = Pattern.compile("([\\w-]+)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s,]+))");
        try (InputStream input = getContentResolver().openInputStream(uri);
             BufferedReader reader = new BufferedReader(new InputStreamReader(input, "UTF-8"))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;
                if (line.startsWith("#EXTINF")) {
                    pendingName = line.substring(line.lastIndexOf(',') >= 0 ? line.lastIndexOf(',') + 1 : 0).trim();
                    pendingGroup = ""; pendingLogo = "";
                    Matcher matcher = attr.matcher(line);
                    while (matcher.find()) {
                        String key = matcher.group(1);
                        String value = matcher.group(2) != null ? matcher.group(2)
                                : matcher.group(3) != null ? matcher.group(3) : matcher.group(4);
                        if ("group-title".equalsIgnoreCase(key)) pendingGroup = value;
                        if ("tvg-logo".equalsIgnoreCase(key)) pendingLogo = value;
                    }
                    if (pendingName.isEmpty()) pendingName = "Channel " + (parsed.size() + 1);
                } else if (!line.startsWith("#") && pendingName != null) {
                    parsed.add(new Channel(pendingName, line, pendingGroup, pendingLogo));
                    pendingName = null; pendingGroup = ""; pendingLogo = "";
                }
            }
            if (parsed.isEmpty()) {
                toast("Playlist terbaca, tetapi tidak ada entri channel yang valid.");
                return;
            }
            channels.clear();
            channels.addAll(parsed);
            currentChannel = -1;
            playlistName = getDisplayName(uri);
            getPreferences(MODE_PRIVATE).edit().putString("playlist_uri", uri.toString())
                    .putString("active_playlist_uri", uri.toString()).apply();
            rememberPlaylist(uri);
            toast("Berhasil memuat " + channels.size() + " channel.");
            if (showBrowser) showChannelBrowser();
        } catch (Exception e) {
            toast("Gagal membaca playlist: " + e.getMessage());
        }
    }

    private String getDisplayName(Uri uri) {
        String name = "Playlist lokal";
        try (Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (index >= 0) name = cursor.getString(index);
            }
        } catch (Exception ignored) {}
        return name;
    }

    private void playChannel(int index) {
        if (index < 0 || index >= channels.size()) return;
        currentChannel = index;
        Channel c = channels.get(index);
        playUrl(c.url, c.name);
    }

    private void playRelative(int delta) {
        if (channels.isEmpty()) { toast("Impor playlist terlebih dahulu."); return; }
        int next = currentChannel < 0 ? 0 : (currentChannel + delta + channels.size()) % channels.size();
        playChannel(next);
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private Bitmap downloadLogo(String address) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(address).openConnection();
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(7000);
            connection.setInstanceFollowRedirects(true);
            connection.setRequestProperty("User-Agent", "XStream/1.0");
            connection.connect();
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) return null;
            try (InputStream stream = connection.getInputStream()) {
                Bitmap bitmap = BitmapFactory.decodeStream(stream);
                if (bitmap == null) return null;
                int max = dp(96);
                int width = bitmap.getWidth(), height = bitmap.getHeight();
                float scale = Math.min(1f, (float) max / Math.max(width, height));
                if (scale < 1f) {
                    Bitmap resized = Bitmap.createScaledBitmap(bitmap,
                            Math.max(1, (int) (width * scale)),
                            Math.max(1, (int) (height * scale)), true);
                    if (resized != bitmap) bitmap.recycle();
                    return resized;
                }
                return bitmap;
            }
        } catch (Exception ignored) {
            return null;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private TextView label(String text, int color, float size) {
        TextView view = new TextView(this);
        view.setText(text); view.setTextColor(color); view.setTextSize(size);
        return view;
    }

    private Button makeButton(String text) {
        Button button = new Button(this);
        button.setText(text);
        button.setTextColor(0xFFFFFFFF);
        button.setTextSize(11);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(0xFF29233D);
        bg.setCornerRadius(dp(14));
        bg.setStroke(dp(1), 0xFF494064);
        button.setBackground(bg);
        button.setAllCaps(false);
        button.setPadding(dp(12), dp(5), dp(12), dp(5));
        return button;
    }

    private void togglePlaybackEngine() {
        useVlc = !useVlc;
        if (!useVlc) vlcFallbackAttempted = false;
        if (engineButton != null) engineButton.setText(useVlc ? "VLC" : "M3");
        if (currentUrl != null) playUrl(currentUrl, currentTitle);
        else if (status != null) status.setText(useVlc ? "Engine VLC dipilih" : "Engine Media3 dipilih");
    }

    public void playUrl(String url, String title) {
        if (url == null || url.trim().isEmpty()) return;
        boolean sameStream = url.equals(currentUrl);
        if (!sameStream) {
            useVlc = false;
            vlcFallbackAttempted = false;
            if (engineButton != null) engineButton.setText("M3");
        }
        currentUrl = url;
        currentTitle = title == null ? "Streaming" : title;
        if (useVlc) {
            playWithVlc(url, currentTitle);
            return;
        }
        try {
            if (playerView == null || vlcVideo == null) buildPlayerScreen();
            if (playerView == null || vlcVideo == null)
                throw new IllegalStateException("Permukaan video belum siap.");
            vlcVideo.setVisibility(View.GONE);
            playerView.setVisibility(View.VISIBLE);
            if (vlcPlayer != null) vlcPlayer.stop();
            if (player == null) {
                DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory()
                        .setUserAgent("Mozilla/5.0 (Linux; Android) XStream/1.0")
                        .setConnectTimeoutMs(15000)
                        .setReadTimeoutMs(30000)
                        .setAllowCrossProtocolRedirects(true);
                DefaultMediaSourceFactory mediaSources =
                        new DefaultMediaSourceFactory(this).setDataSourceFactory(http);
                DefaultRenderersFactory renderers = new DefaultRenderersFactory(this)
                        .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON);
                player = new ExoPlayer.Builder(this, renderers)
                        .setMediaSourceFactory(mediaSources).build();
                player.addListener(new Player.Listener() {
                    @Override public void onPlayerError(PlaybackException error) {
                        runOnUiThread(() -> {
                            if (!useVlc && !vlcFallbackAttempted && currentUrl != null) {
                                vlcFallbackAttempted = true;
                                useVlc = true;
                                if (engineButton != null) engineButton.setText("VLC");
                                if (status != null) status.setText("Media3 gagal; mencoba VLC…");
                                playWithVlc(currentUrl, currentTitle);
                            } else if (!useVlc && status != null) {
                                status.setText("Media3 gagal: " + error.getErrorCodeName());
                            }
                        });
                    }
                });
                playerView.setPlayer(player);
            }
            String lower = url.toLowerCase(java.util.Locale.ROOT);
            MediaItem.Builder item = new MediaItem.Builder().setUri(Uri.parse(url));
            if (lower.contains(".m3u8") || lower.contains("format=m3u8"))
                item.setMimeType(MimeTypes.APPLICATION_M3U8);
            else if (lower.contains(".mpd") || lower.contains("format=mpd"))
                item.setMimeType(MimeTypes.APPLICATION_MPD);
            player.setMediaItem(item.build());
            player.prepare();
            player.play();
            if (status != null) status.setText("LIVE • " + currentTitle);
        } catch (Exception e) {
            if (status != null) status.setText("Player gagal: " + e.getMessage());
        }
    }

    private void playWithVlc(String url, String title) {
        try {
            if (playerView == null || vlcVideo == null) buildPlayerScreen();
            if (playerView == null || vlcVideo == null)
                throw new IllegalStateException("Permukaan VLC belum siap.");
            playerView.setVisibility(View.GONE);
            vlcVideo.setVisibility(View.VISIBLE);
            if (player != null) player.pause();
            if (libVLC == null) {
                ArrayList<String> options = new ArrayList<>();
                options.add("--network-caching=1500");
                options.add("--http-reconnect");
                options.add("--no-drop-late-frames");
                libVLC = new LibVLC(this, options);
            }
            if (vlcPlayer == null) {
                vlcPlayer = new MediaPlayer(libVLC);
                vlcPlayer.attachViews(vlcVideo, null, true, false);
            }
            Media media = new Media(libVLC, Uri.parse(url));
            media.addOption(":network-caching=1500");
            vlcPlayer.setMedia(media);
            media.release();
            vlcPlayer.play();
            if (status != null) status.setText("LIVE • VLC • " + title);
        } catch (Exception e) {
            if (status != null) status.setText("Engine VLC gagal: " + e.getMessage());
        }
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    @Override public void onBackPressed() {
        if (channelDrawer != null && playerStage != null) {
            playerStage.removeView(channelDrawer);
            channelDrawer = null;
        } else if (browserOpen) {
            buildHomeScreen();
        } else {
            super.onBackPressed();
        }
    }

    @Override protected void onStop() {
        super.onStop();
        if (player != null) player.pause();
        if (vlcPlayer != null) vlcPlayer.pause();
    }

    @Override protected void onDestroy() {
        if (player != null) { player.release(); player = null; }
        if (vlcPlayer != null) {
            vlcPlayer.stop();
            vlcPlayer.detachViews();
            vlcPlayer.release();
            vlcPlayer = null;
        }
        if (libVLC != null) { libVLC.release(); libVLC = null; }
        super.onDestroy();
    }
}
