package com.movtery.zalithlauncher.feature.background;

import android.content.Context;
import android.graphics.Matrix;
import android.graphics.SurfaceTexture;
import android.media.MediaPlayer;
import android.view.Surface;
import android.view.TextureView;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleEventObserver;
import androidx.lifecycle.LifecycleOwner;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

/**
 * Plays a muted, looping video behind the launcher (or the loading screen of the game).
 * A TextureView is inserted right under the background ImageView, so no layout file has to change.
 * The video follows the activity (pauses when the app is in the background) and is released by detach().
 * In the game, MainActivity clears the background when rendering starts, so the video never costs game FPS.
 */
public final class VideoBackground {
    private static final Map<ImageView, Holder> HOLDERS = new HashMap<>();

    private VideoBackground() {
    }

    /** @return true when the video view was installed */
    public static boolean attach(Context context, ImageView imageView, File file) {
        try {
            detach(imageView);
            ViewParent parent = imageView.getParent();
            if (!(parent instanceof ViewGroup)) return false;
            Holder holder = new Holder(context, imageView, (ViewGroup) parent, file);
            HOLDERS.put(imageView, holder);
            holder.install();
            return true;
        } catch (Throwable t) {
            detach(imageView);
            return false;
        }
    }

    public static void detach(ImageView imageView) {
        Holder holder = HOLDERS.remove(imageView);
        if (holder != null) holder.remove();
    }

    private static final class Holder implements TextureView.SurfaceTextureListener, LifecycleEventObserver {
        private final Context context;
        private final ImageView imageView;
        private final ViewGroup parent;
        private final File file;
        private TextureView textureView;
        private MediaPlayer player;
        private Surface surface;
        private Lifecycle lifecycle;
        private boolean paused;
        private boolean stillFrame;
        private int videoWidth, videoHeight;

        Holder(Context context, ImageView imageView, ViewGroup parent, File file) {
            this.context = context;
            this.imageView = imageView;
            this.parent = parent;
            this.file = file;
        }

        void install() {
            textureView = new TextureView(context);
            int index = Math.max(0, parent.indexOfChild(imageView));
            parent.addView(textureView, index); // under the ImageView
            ViewGroup.LayoutParams lp = textureView.getLayoutParams();
            lp.width = ViewGroup.LayoutParams.MATCH_PARENT;
            lp.height = ViewGroup.LayoutParams.MATCH_PARENT;
            textureView.setLayoutParams(lp);
            textureView.setTranslationZ(imageView.getTranslationZ());
            textureView.setSurfaceTextureListener(this);
            textureView.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> applyCrop());
            // the ImageView becomes see-through, the video shows below it
            imageView.setImageDrawable(null);
            imageView.setBackground(null);
            if (context instanceof LifecycleOwner) {
                lifecycle = ((LifecycleOwner) context).getLifecycle();
                lifecycle.addObserver(this);
            }
        }

        void remove() {
            try {
                if (lifecycle != null) lifecycle.removeObserver(this);
            } catch (Throwable ignored) {
            }
            if (textureView != null) {
                final TextureView tv = textureView;
                textureView = null;
                tv.setSurfaceTextureListener(null);
                Runnable hideAndDetach = () -> {
                    try {
                        tv.setVisibility(android.view.View.GONE);
                        if (tv.getParent() == parent && parent.isAttachedToWindow()) {
                            parent.removeView(tv);
                        }
                    } catch (Throwable ignored) {
                    } finally {
                        releasePlayer();
                    }
                };
                if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
                    parent.post(hideAndDetach);
                } else {
                    new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> parent.post(hideAndDetach));
                }
            } else {
                releasePlayer();
            }
        }

        private void startPlayer(Surface s) {
            releasePlayer();
            surface = s;
            try {
                MediaPlayer mp = new MediaPlayer();
                player = mp;
                mp.setDataSource(file.getAbsolutePath());
                mp.setSurface(s);
                mp.setLooping(true);
                mp.setVolume(0f, 0f);
                mp.setOnVideoSizeChangedListener((m, w, h) -> {
                    videoWidth = w;
                    videoHeight = h;
                    applyCrop();
                });
                final boolean animated = com.movtery.zalithlauncher.feature.theme.ThemeManager.isAnimated(context);
                stillFrame = !animated;
                mp.setOnSeekCompleteListener(m -> {
                    if (stillFrame) {
                        try {
                            m.pause();
                        } catch (Throwable ignored) {
                        }
                    }
                });
                mp.setOnPreparedListener(m -> {
                    if (!paused) {
                        try {
                            m.start();
                            if (stillFrame) m.seekTo(1500);
                        } catch (Throwable ignored) {
                        }
                    }
                });
                mp.setOnErrorListener((m, what, extra) -> true);
                mp.prepareAsync();
            } catch (Throwable t) {
                releasePlayer();
            }
        }

        private void releasePlayer() {
            if (player != null) {
                try {
                    player.release();
                } catch (Throwable ignored) {
                }
                player = null;
            }
            if (surface != null) {
                surface.release();
                surface = null;
            }
        }

        /** A TextureView stretches the video; scale it back to "fill the screen, keep the proportions, crop the rest". */
        private void applyCrop() {
            TextureView tv = textureView;
            if (tv == null || videoWidth <= 0 || videoHeight <= 0) return;
            float viewW = tv.getWidth(), viewH = tv.getHeight();
            if (viewW <= 0 || viewH <= 0) return;
            float scale = Math.max(viewW / videoWidth, viewH / videoHeight);
            float sx = (videoWidth * scale) / viewW;
            float sy = (videoHeight * scale) / viewH;
            Matrix matrix = new Matrix();
            matrix.setScale(sx, sy, viewW / 2f, viewH / 2f);
            tv.setTransform(matrix);
        }

        @Override
        public void onSurfaceTextureAvailable(@NonNull SurfaceTexture st, int width, int height) {
            startPlayer(new Surface(st));
        }

        @Override
        public void onSurfaceTextureSizeChanged(@NonNull SurfaceTexture st, int width, int height) {
            applyCrop();
        }

        @Override
        public boolean onSurfaceTextureDestroyed(@NonNull SurfaceTexture st) {
            releasePlayer();
            return true;
        }

        @Override
        public void onSurfaceTextureUpdated(@NonNull SurfaceTexture st) {
        }

        @Override
        public void onStateChanged(@NonNull LifecycleOwner source, @NonNull Lifecycle.Event event) {
            try {
                if (event == Lifecycle.Event.ON_PAUSE) {
                    paused = true;
                    if (player != null && player.isPlaying()) player.pause();
                } else if (event == Lifecycle.Event.ON_RESUME) {
                    paused = false;
                    if (player != null && !stillFrame) player.start();
                } else if (event == Lifecycle.Event.ON_DESTROY) {
                    detach(imageView);
                }
            } catch (Throwable ignored) {
            }
        }
    }
}
