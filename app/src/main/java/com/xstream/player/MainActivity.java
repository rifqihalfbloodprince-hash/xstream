package com.xstream.player;

import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.MediaItem;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;

public class MainActivity extends AppCompatActivity {
    private ExoPlayer player;
    private PlayerView playerView;
    private TextView status;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(0xFF080812);
        getWindow().setNavigationBarColor(0xFF080812);
        buildPlayerScreen();
    }

    private void buildPlayerScreen() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF080812);

        LinearLayout videoFrame = new LinearLayout(this);
        videoFrame.setOrientation(LinearLayout.VERTICAL);
        videoFrame.setBackgroundColor(0xFF000000);

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(16, 12, 16, 8);
        TextView identity = new TextView(this);
        identity.setText("XStream  •  Live Player");
        identity.setTextColor(0xFFFFFFFF);
        identity.setTextSize(16);
        identity.setTypeface(null, 1);
        top.addView(identity, new LinearLayout.LayoutParams(0, -2, 1f));
        Button channels = makeButton("CHANNELS");
        channels.setOnClickListener(v -> toast("Channel browser is not implemented yet."));
        top.addView(channels);
        videoFrame.addView(top);

        playerView = new PlayerView(this);
        playerView.setUseController(false);
        videoFrame.addView(playerView, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout controls = new LinearLayout(this);
        controls.setGravity(Gravity.CENTER);
        controls.setPadding(8, 8, 8, 12);
        Button previous = makeButton("PREV");
        Button play = makeButton("PLAY");
        Button next = makeButton("NEXT");
        previous.setOnClickListener(v -> toast("Previous channel will be connected to the channel list."));
        play.setOnClickListener(v -> {
            if (player == null) return;
            if (player.isPlaying()) { player.pause(); play.setText("PLAY"); }
            else { player.play(); play.setText("PAUSE"); }
        });
        next.setOnClickListener(v -> toast("Next channel will be connected to the channel list."));
        controls.addView(previous);
        controls.addView(play);
        controls.addView(next);
        videoFrame.addView(controls);
        root.addView(videoFrame, new LinearLayout.LayoutParams(-1, 0, 1f));

        status = new TextView(this);
        status.setText("LIVE  •  Belum ada channel dipilih");
        status.setTextColor(0xFFB9B6CC);
        status.setPadding(16, 14, 16, 14);
        root.addView(status);

        LinearLayout footer = new LinearLayout(this);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(8, 4, 8, 12);
        Button audio = makeButton("AUDIO");
        Button auto = makeButton("AUTO");
        Button aspect = makeButton("ASPECT");
        audio.setOnClickListener(v -> toast("Audio track selection is not wired yet."));
        auto.setOnClickListener(v -> toast("Quality selection is not wired yet."));
        aspect.setOnClickListener(v -> toast("Aspect controls are not wired yet."));
        footer.addView(audio);
        footer.addView(auto);
        footer.addView(aspect);
        root.addView(footer);
        setContentView(root);
    }

    private Button makeButton(String label) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextColor(0xFFFFFFFF);
        button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF29233D));
        return button;
    }

    public void playUrl(String url, String title) {
        if (url == null || url.trim().isEmpty()) return;
        if (player == null) {
            player = new ExoPlayer.Builder(this).build();
            playerView.setPlayer(player);
        }
        player.setMediaItem(MediaItem.fromUri(Uri.parse(url)));
        player.prepare();
        player.play();
        status.setText("LIVE  •  " + (title == null ? "Streaming" : title));
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    @Override protected void onStop() {
        super.onStop();
        if (player != null) player.pause();
    }

    @Override protected void onDestroy() {
        if (player != null) { player.release(); player = null; }
        super.onDestroy();
    }
}
