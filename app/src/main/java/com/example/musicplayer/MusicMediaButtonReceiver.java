package com.example.musicplayer;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import androidx.media.session.MediaButtonReceiver;

public class MusicMediaButtonReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        try {
            MediaButtonReceiver.handleIntent(MusicManager.getInstance().getMediaSession(), intent);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
