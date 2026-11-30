package org.telegram.friendsgram;

import android.content.Context;
import android.graphics.BitmapFactory;
import android.media.MediaMetadataRetriever;
import android.net.Uri;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.tgnet.TLRPC;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.util.Locale;

/** A checked local animation used by the ordinary Telegram media upload. */
public final class GifUpload {
    public static final int GIF = -2;
    public static final int MP4 = -3;
    public final File file;
    public final String name;
    private final int kind;
    private final int width;
    private final int height;
    private final double seconds;

    private GifUpload(File file, int kind, int width, int height, double seconds) {
        this.file = file;
        this.kind = kind;
        this.width = width;
        this.height = height;
        this.seconds = seconds;
        name = kind == GIF ? "animation.gif" : "animation.mp4";
    }

    public static int kind(TLRPC.Document document) {
        if (document == null || document.friendsGramMedia != null) return 0;
        if ("image/gif".equals(document.mime_type)) return GIF;
        if (!"video/mp4".equals(document.mime_type)) return 0;
        boolean animated = false;
        boolean named = isAnimationName(document.file_name);
        for (TLRPC.DocumentAttribute attribute : document.attributes) {
            if (attribute instanceof TLRPC.TL_documentAttributeVideo && attribute.round_message
                    || attribute instanceof TLRPC.TL_documentAttributeAudio) return 0;
            if (attribute instanceof TLRPC.TL_documentAttributeAnimated) animated = true;
            if (attribute instanceof TLRPC.TL_documentAttributeFilename) named |= isAnimationName(attribute.file_name);
        }
        return animated || named ? MP4 : 0;
    }

    private static boolean isAnimationName(String name) {
        return name != null && name.toLowerCase(Locale.ROOT).endsWith(".gif.mp4");
    }

    public static GifUpload stage(Context context, File source, int kind) throws Exception {
        if (!source.isFile() || AndroidUtilities.isInternalUri(Uri.fromFile(source))) {
            throw new IOException("Animation source is unavailable.");
        }
        File file = File.createTempFile("fg-gif-", kind == GIF ? ".gif" : ".mp4", context.getCacheDir());
        boolean complete = false;
        try {
            if (!AndroidUtilities.copyFile(source, file)) throw new IOException("Could not read animation.");
            GifUpload upload;
            if (kind == GIF) {
                BitmapFactory.Options bounds = new BitmapFactory.Options();
                bounds.inJustDecodeBounds = true;
                BitmapFactory.decodeFile(file.getAbsolutePath(), bounds);
                if (!"image/gif".equals(bounds.outMimeType) || bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                    throw new IOException("Invalid GIF.");
                }
                upload = new GifUpload(file, kind, bounds.outWidth, bounds.outHeight, 0);
            } else {
                upload = inspectMp4(file);
            }
            complete = true;
            return upload;
        } finally {
            if (!complete) file.delete();
        }
    }

    public static GifUpload inspectMp4(File file) throws Exception {
        try (RandomAccessFile container = new RandomAccessFile(file, "r")) {
            if (container.readInt() < 8 || container.readInt() != 0x66747970) {
                throw new IOException("Invalid MP4 animation.");
            }
        }
        MediaMetadataRetriever metadata = new MediaMetadataRetriever();
        try {
            metadata.setDataSource(file.getAbsolutePath());
            if (!"yes".equals(metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO))
                    || "yes".equals(metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO))) {
                throw new IOException("MP4 animations must contain video without an audio track.");
            }
            int w = Integer.parseInt(metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH));
            int h = Integer.parseInt(metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT));
            long ms = Long.parseLong(metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));
            if (w <= 0 || h <= 0 || w > 1280 || h > 1280 || ms <= 0) {
                throw new IOException("Invalid MP4 animation dimensions or duration.");
            }
            return new GifUpload(file, MP4, w, h, ms / 1000.0);
        } finally {
            metadata.release();
        }
    }

    public void markDocument(TLRPC.Document document) {
        document.attributes.add(new TLRPC.TL_documentAttributeAnimated());
        document.attributes.add(videoAttribute());
    }

    private TLRPC.TL_documentAttributeVideo videoAttribute() {
        TLRPC.TL_documentAttributeVideo video = new TLRPC.TL_documentAttributeVideo();
        video.w = width;
        video.h = height;
        video.duration = seconds;
        video.nosound = true;
        return video;
    }

    public TLRPC.TL_inputMediaUploadedDocument input(TLRPC.InputFile uploaded, boolean spoiler) {
        TLRPC.TL_inputMediaUploadedDocument media = new TLRPC.TL_inputMediaUploadedDocument();
        media.file = uploaded;
        media.mime_type = kind == GIF ? "image/gif" : "video/mp4";
        media.spoiler = spoiler;
        media.nosound_video = kind == MP4;
        TLRPC.TL_documentAttributeFilename filename = new TLRPC.TL_documentAttributeFilename();
        filename.file_name = name;
        media.attributes.add(filename);
        media.attributes.add(new TLRPC.TL_documentAttributeAnimated());
        if (kind == GIF) {
            TLRPC.TL_documentAttributeImageSize dimensions = new TLRPC.TL_documentAttributeImageSize();
            dimensions.w = width;
            dimensions.h = height;
            media.attributes.add(dimensions);
        } else {
            media.attributes.add(videoAttribute());
        }
        return media;
    }
}
