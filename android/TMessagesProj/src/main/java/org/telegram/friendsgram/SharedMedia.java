package org.telegram.friendsgram;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Build;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLoader;
import org.telegram.tgnet.TLRPC;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class SharedMedia {
    public static final String WIRE_MIME = "application/x-friendsgram";
    public static final String WIRE_NAME = "attachment.fg";
    public static final String ERROR = "Unable to decrypt this FriendsGram attachment.";
    public static final ExecutorService STAGING = Executors.newSingleThreadExecutor();

    public static final class Upload {
        final SharedContentCipher cipher;
        final byte[] binding;
        public final File file;
        final long fileSize;
        final long encryptedSize;
        final byte[] thumbnail;

        private Upload(SharedContentCipher cipher, byte[] binding, File file, long fileSize, byte[] thumbnail) {
            this.cipher = cipher;
            this.binding = binding;
            this.file = file;
            this.fileSize = fileSize;
            encryptedSize = file.length();
            this.thumbnail = thumbnail;
        }
    }

    public static final class View {
        final SharedContentCipher cipher;
        final String envelope;
        final TLRPC.MessageMedia wireMedia;
        public final SharedMediaCipher.Metadata metadata;
        public final TLRPC.MessageMedia media;

        private View(SharedContentCipher cipher, String envelope, TLRPC.MessageMedia wireMedia,
                     SharedMediaCipher.Metadata metadata, TLRPC.MessageMedia media) {
            this.cipher = cipher;
            this.envelope = envelope;
            this.wireMedia = wireMedia;
            this.metadata = metadata;
            this.media = media;
        }

        public String localFileName() {
            String extension = metadata.kind == SharedMediaCipher.FILE && isGif(metadata.mime, metadata.name)
                    ? ".gif" : FileLoader.getExtensionByMimeType(metadata.mime);
            if (extension == null || !extension.matches("\\.[a-zA-Z0-9]{1,10}")) {
                int dot = metadata.name.lastIndexOf('.');
                extension = dot >= 0 ? metadata.name.substring(dot) : "";
                if (!extension.matches("\\.[a-zA-Z0-9]{1,10}")) {
                    extension = ".bin";
                }
            }
            return "fg_" + metadata.cacheId() + extension;
        }

        public void decryptFile(File ciphertext, File unpublished) throws Exception {
            if (SharedKeyStore.require(ApplicationLoader.applicationContext) != cipher ||
                    ciphertext.length() != metadata.encryptedSize) {
                throw new GeneralSecurityException("Encrypted attachment does not match its message.");
            }
            try (FileInputStream input = new FileInputStream(ciphertext); FileOutputStream output = new FileOutputStream(unpublished)) {
                SharedMediaCipher.decrypt(cipher, input, output, metadata);
            }
        }
    }

    private SharedMedia() {}

    public static Upload stage(Context context, File source, int previewKind) throws Exception {
        if (!source.isFile() || AndroidUtilities.isInternalUri(Uri.fromFile(source))) {
            throw new IOException("Attachment source is unavailable.");
        }
        SharedContentCipher cipher = SharedKeyStore.require(context);
        File directory = new File(context.getCacheDir(), "friendsgram-staging");
        if (!directory.isDirectory() && !directory.mkdirs()) {
            throw new IOException("Unable to create the encrypted attachment cache.");
        }
        File staged = File.createTempFile("upload-", ".fg", directory);
        boolean complete = false;
        try {
            byte[] binding = SharedMediaCipher.newBinding();
            long size;
            try (FileInputStream input = new FileInputStream(source); FileOutputStream output = new FileOutputStream(staged)) {
                size = SharedMediaCipher.encrypt(cipher, input, output, binding);
            }
            Upload upload = new Upload(cipher, binding, staged, size, thumbnail(source, previewKind));
            complete = true;
            return upload;
        } finally {
            if (!complete) {
                staged.delete();
            }
        }
    }

    public static TLRPC.TL_inputMediaUploadedDocument opaqueInput(TLRPC.InputFile source) throws GeneralSecurityException {
        if (source == null || source.friendsGramUpload == null || source.parts <= 0 ||
                !(source instanceof TLRPC.TL_inputFile || source instanceof TLRPC.TL_inputFileBig)) {
            throw new GeneralSecurityException("No encrypted attachment upload is available.");
        }
        TLRPC.InputFile file = source instanceof TLRPC.TL_inputFileBig
                ? new TLRPC.TL_inputFileBig() : new TLRPC.TL_inputFile();
        file.id = source.id;
        file.parts = source.parts;
        file.name = WIRE_NAME;
        file.md5_checksum = "";
        TLRPC.TL_inputMediaUploadedDocument wire = new TLRPC.TL_inputMediaUploadedDocument();
        wire.file = file;
        wire.mime_type = WIRE_MIME;
        TLRPC.TL_documentAttributeFilename name = new TLRPC.TL_documentAttributeFilename();
        name.file_name = WIRE_NAME;
        wire.attributes.add(name);
        return wire;
    }

    static String sealCaption(SharedContentCipher cipher, TLRPC.MessageMedia original, TLRPC.InputFile file, String caption)
            throws Exception {
        Upload upload = file.friendsGramUpload;
        if (upload == null || upload.cipher != cipher || original == null) {
            throw new GeneralSecurityException("Attachment key changed during upload.");
        }
        int kind;
        int width = 0, height = 0;
        double duration = 0;
        boolean roundVideo = false;
        String name;
        String mime;
        byte[] waveform = new byte[0];
        if (original instanceof TLRPC.TL_messageMediaPhoto && original.photo != null) {
            kind = SharedMediaCipher.PHOTO;
            for (TLRPC.PhotoSize size : original.photo.sizes) {
                if (size != null && (long) size.w * size.h > (long) width * height) {
                    width = size.w;
                    height = size.h;
                }
            }
            name = "photo.jpg";
            mime = "image/jpeg";
        } else if (original instanceof TLRPC.TL_messageMediaDocument && original.document != null) {
            TLRPC.Document document = original.document;
            kind = SharedMediaCipher.FILE;
            name = safeName(document.file_name);
            mime = safeMime(document.mime_type);
            TLRPC.DocumentAttribute imageSize = null;
            for (TLRPC.DocumentAttribute attribute : document.attributes) {
                if (attribute instanceof TLRPC.TL_documentAttributeFilename) {
                    name = safeName(attribute.file_name);
                } else if (attribute instanceof TLRPC.TL_documentAttributeImageSize) {
                    imageSize = attribute;
                } else if (attribute instanceof TLRPC.TL_documentAttributeVideo && mime.startsWith("video/")) {
                    kind = SharedMediaCipher.VIDEO;
                    width = attribute.w;
                    height = attribute.h;
                    duration = attribute.duration;
                    if (attribute.round_message) throw new GeneralSecurityException("Round video messages are disabled.");
                } else if (attribute instanceof TLRPC.TL_documentAttributeAudio && attribute.voice) {
                    kind = SharedMediaCipher.VOICE;
                    duration = attribute.duration;
                    if (attribute.waveform != null) {
                        waveform = Arrays.copyOf(attribute.waveform, Math.min(attribute.waveform.length, 128));
                    }
                }
            }
            if (kind == SharedMediaCipher.FILE && isGif(mime, name)) {
                mime = "image/gif";
                if (imageSize != null && imageSize.w > 0 && imageSize.w <= 32768
                        && imageSize.h > 0 && imageSize.h <= 32768) {
                    width = imageSize.w;
                    height = imageSize.h;
                }
            }
            if (kind == SharedMediaCipher.VIDEO && document.attributes.stream()
                    .anyMatch(attribute -> attribute instanceof TLRPC.TL_documentAttributeAnimated)
                    && "video/mp4".equals(mime)) {
                if (!name.toLowerCase(java.util.Locale.ROOT).endsWith(".mp4")) name += ".mp4";
                name = name.substring(0, Math.min(name.length() - 4, 232)) + ".gif.mp4";
            }
        } else {
            throw new GeneralSecurityException("Unsupported encrypted attachment type.");
        }
        return SharedMediaCipher.encode(cipher, new SharedMediaCipher.Metadata(upload.binding, kind, upload.fileSize,
                upload.encryptedSize, width, height, duration, roundVideo, original.spoiler, name, mime,
                caption == null ? "" : caption, upload.thumbnail, waveform));
    }

    public static boolean isProtected(TLRPC.Message message) {
        return message != null && (SharedMediaCipher.isEnvelope(message.message)
                || message.media != null && message.media.document != null &&
                WIRE_MIME.equals(message.media.document.mime_type));
    }

    public static View open(TLRPC.Message message) {
        if (!isProtected(message)) {
            return null;
        }
        try {
            return open(SharedKeyStore.require(ApplicationLoader.applicationContext), message);
        } catch (Exception unavailable) {
            return null;
        }
    }

    static View open(SharedContentCipher cipher, TLRPC.Message message) {
        if (!isProtected(message) || !(message.media instanceof TLRPC.TL_messageMediaDocument)) {
            return null;
        }
        TLRPC.Document remote = message.media.document;
        if (!(remote instanceof TLRPC.TL_document) || !WIRE_MIME.equals(remote.mime_type)) {
            return null;
        }
        try {
            View cached = message.friendsGramMediaView;
            if (cached != null && cached.cipher == cipher && cached.wireMedia == message.media
                    && cached.envelope.equals(message.message)) {
                return cached;
            }
            SharedMediaCipher.Metadata metadata = SharedMediaCipher.decode(cipher, message.message);
            if (metadata.encryptedSize != remote.size) {
                return null;
            }
            TLRPC.TL_document document = new TLRPC.TL_document();
            document.id = remote.id;
            document.access_hash = remote.access_hash;
            document.file_reference = remote.file_reference;
            document.dc_id = remote.dc_id;
            document.date = remote.date;
            document.size = metadata.fileSize;
            boolean gif = metadata.kind == SharedMediaCipher.FILE && isGif(metadata.mime, metadata.name);
            document.mime_type = gif ? "image/gif" : safeMime(metadata.mime);
            TLRPC.TL_documentAttributeFilename name = new TLRPC.TL_documentAttributeFilename();
            name.file_name = safeName(metadata.name);
            document.attributes.add(name);
            TLRPC.PhotoSize thumb = null;
            if (metadata.thumbnail.length != 0) {
                thumb = new TLRPC.TL_photoStrippedSize();
                thumb.type = "i";
                thumb.bytes = metadata.thumbnail;
            }
            TLRPC.MessageMedia result;
            if (metadata.kind == SharedMediaCipher.PHOTO) {
                TLRPC.TL_photo photo = new TLRPC.TL_photo();
                photo.id = remote.id;
                photo.dc_id = remote.dc_id;
                photo.access_hash = remote.access_hash;
                photo.file_reference = remote.file_reference;
                photo.date = remote.date;
                TLRPC.TL_photoSize full = new TLRPC.TL_photoSize();
                full.w = Math.max(1, metadata.width);
                full.h = Math.max(1, metadata.height);
                full.size = (int) metadata.fileSize;
                full.type = "x";
                full.location = new TLRPC.TL_fileLocationToBeDeprecated();
                full.location.volume_id = remote.id;
                full.location.local_id = remote.dc_id;
                full.location.dc_id = remote.dc_id;
                full.friendsGramDocument = document;
                full.location.friendsGramDocument = document;
                photo.sizes.add(full);
                if (thumb != null) {
                    photo.sizes.add(thumb);
                }
                TLRPC.TL_messageMediaPhoto media = new TLRPC.TL_messageMediaPhoto();
                media.photo = photo;
                result = media;
            } else {
                if (metadata.kind == SharedMediaCipher.VIDEO) {
                    TLRPC.TL_documentAttributeVideo video = new TLRPC.TL_documentAttributeVideo();
                    video.w = Math.max(1, metadata.width);
                    video.h = Math.max(1, metadata.height);
                    video.duration = metadata.duration;
                    video.round_message = metadata.roundVideo;
                    document.attributes.add(video);
                    if ("video/mp4".equals(metadata.mime) && metadata.name.endsWith(".gif.mp4")) {
                        document.attributes.add(new TLRPC.TL_documentAttributeAnimated());
                    }
                } else if (metadata.kind == SharedMediaCipher.VOICE) {
                    TLRPC.TL_documentAttributeAudio audio = new TLRPC.TL_documentAttributeAudio();
                    audio.duration = metadata.duration;
                    audio.voice = true;
                    audio.waveform = metadata.waveform;
                    audio.flags = audio.waveform.length > 0 ? 4 : 0;
                    document.attributes.add(audio);
                } else if (gif) {
                    document.attributes.add(new TLRPC.TL_documentAttributeAnimated());
                    if (metadata.width > 0 && metadata.height > 0) {
                        TLRPC.TL_documentAttributeImageSize dimensions = new TLRPC.TL_documentAttributeImageSize();
                        dimensions.w = metadata.width;
                        dimensions.h = metadata.height;
                        document.attributes.add(dimensions);
                    }
                }
                if (thumb != null) {
                    document.thumbs.add(thumb);
                    document.flags |= 1;
                }
                TLRPC.TL_messageMediaDocument media = new TLRPC.TL_messageMediaDocument();
                media.document = document;
                media.video = metadata.kind == SharedMediaCipher.VIDEO && !metadata.roundVideo;
                media.round = metadata.roundVideo;
                media.voice = metadata.kind == SharedMediaCipher.VOICE;
                result = media;
            }
            result.flags = 1;
            result.spoiler = metadata.spoiler;
            View view = new View(cipher, message.message, message.media, metadata, result);
            document.friendsGramMedia = view;
            message.friendsGramMediaView = view;
            return view;
        } catch (Exception invalid) {
            return null;
        }
    }

    private static String safeName(String value) {
        if (value == null || value.isEmpty()) {
            return "attachment";
        }
        String name = value.replaceAll("[\\\\/:\\p{Cntrl}]", "_");
        return name.substring(0, Math.min(name.length(), 240));
    }

    private static boolean isGif(String mime, String name) {
        return "image/gif".equalsIgnoreCase(mime) || name.toLowerCase(java.util.Locale.ROOT).endsWith(".gif");
    }

    private static String safeMime(String value) {
        return value != null && value.length() <= 100 && value.matches("[a-zA-Z0-9.+_-]+/[a-zA-Z0-9.+_-]+")
                ? value : "application/octet-stream";
    }

    private static byte[] thumbnail(File source, int kind) {
        if (kind != SharedMediaCipher.PHOTO && kind != SharedMediaCipher.VIDEO) {
            return new byte[0];
        }
        Bitmap image = null;
        try {
            if (kind == SharedMediaCipher.PHOTO) {
                BitmapFactory.Options options = new BitmapFactory.Options();
                options.inJustDecodeBounds = true;
                BitmapFactory.decodeFile(source.getPath(), options);
                options.inSampleSize = 1;
                while (Math.max(options.outWidth, options.outHeight) / options.inSampleSize > 128) {
                    options.inSampleSize *= 2;
                }
                options.inJustDecodeBounds = false;
                image = BitmapFactory.decodeFile(source.getPath(), options);
            } else {
                MediaMetadataRetriever retriever = new MediaMetadataRetriever();
                try {
                    retriever.setDataSource(source.getPath());
                    image = Build.VERSION.SDK_INT >= 27
                            ? retriever.getScaledFrameAtTime(-1, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 64, 64)
                            : retriever.getFrameAtTime(-1);
                } finally {
                    retriever.release();
                }
            }
            if (image != null) {
                int longest = Math.max(image.getWidth(), image.getHeight());
                for (int size : new int[]{48, 32, 20}) {
                    Bitmap scaled = Bitmap.createScaledBitmap(image, Math.max(1, image.getWidth() * size / longest),
                            Math.max(1, image.getHeight() * size / longest), true);
                    try {
                        ByteArrayOutputStream output = new ByteArrayOutputStream();
                        if (scaled.compress(Bitmap.CompressFormat.JPEG, 45, output)
                                && output.size() <= SharedMediaCipher.MAX_THUMBNAIL_BYTES) {
                            return output.toByteArray();
                        }
                    } finally {
                        if (scaled != image) {
                            scaled.recycle();
                        }
                    }
                }
            }
        } catch (Exception | OutOfMemoryError unavailable) {
            // The authenticated full attachment remains available.
        } finally {
            if (image != null) {
                image.recycle();
            }
        }
        return new byte[0];
    }
}
