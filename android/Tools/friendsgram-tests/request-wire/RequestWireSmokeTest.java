package org.telegram.friendsgram;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.lang.reflect.Constructor;
import java.security.SecureRandom;
import java.util.Arrays;

import org.telegram.tgnet.SerializedData;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;

public final class RequestWireSmokeTest {
    public static void main(String[] args) throws Exception {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        SharedContentCipher receiver = new SharedContentCipher(key);
        TLRPC.TL_inputPeerUser person = new TLRPC.TL_inputPeerUser();
        person.user_id = 1;
        person.access_hash = 2;
        TLRPC.TL_inputPeerChat group = new TLRPC.TL_inputPeerChat();
        group.chat_id = 3;
        String text = "پیام English 🌿";
        String quote = "Plaintext quote canary";
        TLRPC.TL_messages_sendMessage send = new TLRPC.TL_messages_sendMessage();
        send.peer = person;
        send.message = text;
        send.random_id = 4;
        TLRPC.TL_inputReplyToMessage reply = new TLRPC.TL_inputReplyToMessage();
        reply.flags = 4;
        reply.reply_to_msg_id = 5;
        reply.quote_text = quote;
        send.reply_to = reply;

        rejects(() -> SharedMessageTransport.prepare(null, send));
        SharedKeyStore.testCipher = new SharedContentCipher(key);
        Arrays.fill(key, (byte) 0);

        TLRPC.TL_messages_sendMessage wire = (TLRPC.TL_messages_sendMessage) SharedMessageTransport.prepare(null, send);
        check(wire != send && wire.peer == person && wire.random_id == send.random_id, "private routing");
        check(send.message.equals(text) && send.friendsGramWireText.equals(wire.message), "local and wire copies");
        check(wire.reply_to.reply_to_msg_id == 5 && wire.reply_to.quote_text == null, "only reply ID");
        check(receiver.decryptText(wire.message).equals(text), "private ciphertext");
        checkBody(wire, wire.message, text, quote, TLRPC.TL_messages_sendMessage.constructor, 3);
        writeFixture(args, "private", wire);

        send.peer = group;
        wire = (TLRPC.TL_messages_sendMessage) SharedMessageTransport.prepare(null, send);
        check(wire.peer == group && receiver.decryptText(wire.message).equals(text), "group routing");
        checkBody(wire, wire.message, text, quote, TLRPC.TL_messages_sendMessage.constructor, 3);
        writeFixture(args, "group", wire);

        TLRPC.TL_messages_editMessage edit = new TLRPC.TL_messages_editMessage();
        edit.peer = group;
        edit.id = 5;
        edit.message = "Modified " + text;
        TLRPC.TL_messages_editMessage wireEdit = (TLRPC.TL_messages_editMessage) SharedMessageTransport.prepare(null, edit);
        check(receiver.decryptText(wireEdit.message).equals(edit.message), "encrypted edit");
        check(wireEdit.id == edit.id, "edit routing");
        checkBody(wireEdit, wireEdit.message, edit.message, quote, TLRPC.TL_messages_editMessage.constructor, 2050);
        writeFixture(args, "edit", wireEdit);

        rejects(() -> SharedMessageTransport.prepare(null, new TLRPC.TL_upload_saveFilePart()));
        rejects(() -> SharedMessageTransport.prepare(null, new TLRPC.TL_messages_sendMedia()));
        rejects(() -> SharedMessageTransport.prepare(null, new TLRPC.TL_messages_saveDraft()));
        rejects(() -> SharedMessageTransport.prepare(null, new TLRPC.TL_messages_forwardMessages()));
        check(SharedMessageTransport.displayText(null, text, true).equals("Legacy unencrypted message"), "legacy label");
        check(SharedMessageTransport.displayText(null, "FG1:invalid", true)
                .equals("Unable to decrypt this FriendsGram message."), "bad ciphertext label");
        testMedia(receiver, group, args);
        testProfileUpload(group);
        testGifUpload(receiver, person, GifUpload.GIF, "image/gif", args, "gif");
        testGifUpload(receiver, group, GifUpload.MP4, "video/mp4", args, "animation-mp4");

        System.out.println("PASS: encrypted messaging and media, GIF exceptions in private/group chats, profile uploads, and blocked raw uploads.");
    }

    private static void testGifUpload(SharedContentCipher receiver, TLRPC.InputPeer peer, int kind, String mime,
                                      String[] args, String fixture) throws Exception {
        TLRPC.TL_document document = new TLRPC.TL_document();
        document.mime_type = "video/mp4";
        check(GifUpload.kind(document) == 0, "ordinary MP4 stays protected");
        document.file_name = "animation.gif.mp4";
        check(GifUpload.kind(document) == GifUpload.MP4, "explicit MP4 animation");
        TLRPC.TL_documentAttributeVideo round = new TLRPC.TL_documentAttributeVideo();
        round.round_message = true;
        document.attributes.add(round);
        check(GifUpload.kind(document) == 0, "round video excluded from animation");

        Constructor<GifUpload> verified = GifUpload.class.getDeclaredConstructor(
                File.class, int.class, int.class, int.class, double.class);
        verified.setAccessible(true);
        GifUpload gif = verified.newInstance(new File("unused"), kind, 80, 64, 1.5);
        if (kind == GifUpload.MP4) {
            TLRPC.TL_document selected = new TLRPC.TL_document();
            selected.mime_type = "video/mp4";
            selected.file_name = "unrenamed.mp4";
            check(GifUpload.kind(selected) == 0, "unselected MP4 stays encrypted");
            gif.markDocument(selected);
            check(GifUpload.kind(selected) == GifUpload.MP4 && selected.attributes.get(1).nosound,
                    "explicit GIF choice marks an unrenamed MP4 as a silent animation");
        }
        TLRPC.TL_upload_saveFilePart part = new TLRPC.TL_upload_saveFilePart();
        part.friendsGramGif = gif;
        check(SharedMessageTransport.prepare(null, part) == part, "animation parts allowed");
        TLRPC.TL_inputFile file = new TLRPC.TL_inputFile();
        file.id = 42;
        file.parts = 1;
        file.name = gif.name;
        file.md5_checksum = "";
        file.friendsGramGif = gif;
        TLRPC.TL_messages_sendMedia send = new TLRPC.TL_messages_sendMedia();
        send.peer = peer;
        send.random_id = 9;
        send.message = "Private animation caption";
        send.media = new TLRPC.TL_inputMediaUploadedPhoto();
        send.media.file = file;
        rejects(() -> SharedMessageTransport.prepare(null, send));
        send.media = new TLRPC.TL_inputMediaUploadedDocument();
        send.media.file = file;
        TLRPC.TL_messages_sendMedia wire = (TLRPC.TL_messages_sendMedia) SharedMessageTransport.prepare(null, send);
        check(wire.peer == peer && mime.equals(wire.media.mime_type) && wire.media.file == file, "ordinary animation RPC");
        check(wire.media.attributes.get(1) instanceof TLRPC.TL_documentAttributeAnimated, "animated attribute");
        check(receiver.decryptText(wire.message).equals(send.message), "animation caption remains protected");
        writeFixture(args, fixture, wire);
        file.name = "other.pdf";
        rejects(() -> SharedMessageTransport.prepare(null, send));
    }

    private static void testProfileUpload(TLRPC.InputPeer peer) throws Exception {
        TLRPC.TL_upload_saveFilePart part = new TLRPC.TL_upload_saveFilePart();
        rejects(() -> SharedMessageTransport.prepare(null, part));
        part.friendsGramProfilePhoto = true;
        check(SharedMessageTransport.prepare(null, part) == part, "dedicated profile upload part");

        TLRPC.TL_inputFile file = new TLRPC.TL_inputFile();
        file.name = "avatar.jpg";
        TLRPC.TL_photos_uploadProfilePhoto profile = new TLRPC.TL_photos_uploadProfilePhoto();
        profile.flags = 1;
        profile.file = file;
        rejects(() -> SharedMessageTransport.prepare(null, profile));
        file.friendsGramProfilePhoto = true;
        check(SharedMessageTransport.prepare(null, profile) == profile, "ordinary own-profile photo");
        profile.flags |= 8;
        rejects(() -> SharedMessageTransport.prepare(null, profile));
        profile.flags = 1;
        profile.video = file;
        rejects(() -> SharedMessageTransport.prepare(null, profile));

        TLRPC.TL_messages_sendMedia chat = new TLRPC.TL_messages_sendMedia();
        chat.peer = peer;
        chat.media = new TLRPC.TL_inputMediaUploadedPhoto();
        chat.media.file = file;
        rejects(() -> SharedMessageTransport.prepare(null, chat));
    }

    private static void testMedia(SharedContentCipher receiver, TLRPC.InputPeer peer, String[] args) throws Exception {
        SharedContentCipher writer = SharedKeyStore.testCipher;
        String caption = "Caption متن 🌿";
        String filename = "secret-file.pdf";
        byte[] thumb = "Thumbnail canary".getBytes(StandardCharsets.UTF_8);
        byte[] fileBytes = "Plain file canary".getBytes(StandardCharsets.UTF_8);
        byte[] binding = SharedMediaCipher.newBinding();
        ByteArrayOutputStream encrypted = new ByteArrayOutputStream();
        SharedMediaCipher.encrypt(writer, new ByteArrayInputStream(fileBytes), encrypted, binding);
        Path staged = Files.createTempFile("friendsgram-wire-test-", ".fg");
        try {
            Files.write(staged, encrypted.toByteArray());
            Constructor<SharedMedia.Upload> completed = SharedMedia.Upload.class.getDeclaredConstructor(
                    SharedContentCipher.class, byte[].class, File.class, long.class, byte[].class);
            completed.setAccessible(true);
            TLRPC.TL_upload_saveFilePart part = new TLRPC.TL_upload_saveFilePart();
            part.friendsGramUpload = completed.newInstance(writer, binding, staged.toFile(), (long) fileBytes.length, thumb);
            check(SharedMessageTransport.prepare(null, part) == part, "staged upload approved");

            TLRPC.TL_messages_sendMedia send = new TLRPC.TL_messages_sendMedia();
            send.peer = peer;
            send.message = caption;
            send.random_id = 6;
            TLRPC.TL_inputFile input = new TLRPC.TL_inputFile();
            input.id = 7;
            input.parts = 1;
            input.name = filename;
            input.friendsGramUpload = part.friendsGramUpload;
            TLRPC.TL_inputMediaUploadedDocument original = new TLRPC.TL_inputMediaUploadedDocument();
            original.file = input;
            original.thumb = new TLRPC.TL_inputFile();
            original.mime_type = "application/pdf";
            send.media = original;
            TLRPC.TL_messageMediaDocument local = new TLRPC.TL_messageMediaDocument();
            local.document = new TLRPC.TL_document();
            local.document.file_name = filename;
            local.document.mime_type = "application/pdf";
            send.friendsGramOriginalMedia = local;
            TLRPC.TL_messages_sendMedia wire = (TLRPC.TL_messages_sendMedia) SharedMessageTransport.prepare(null, send);
            String raw = new String(serialize(wire), StandardCharsets.UTF_8);
            check(raw.contains("attachment.fg") && raw.contains(SharedMedia.WIRE_MIME)
                    && raw.contains(wire.message) && !raw.contains(filename) && !raw.contains(original.mime_type)
                    && !raw.contains(caption) && !raw.contains(new String(thumb, StandardCharsets.UTF_8)),
                    "only opaque fields in sendMedia");
            check(wire.media.thumb == null && wire.media.attributes.size() == 1, "no server thumbnail or attributes");
            writeFixture(args, "media", wire);

            TLRPC.TL_messageMediaDocument remote = new TLRPC.TL_messageMediaDocument();
            remote.document = new TLRPC.TL_document();
            remote.document.id = 100;
            remote.document.dc_id = 1;
            remote.document.size = encrypted.size();
            remote.document.mime_type = SharedMedia.WIRE_MIME;
            TLRPC.TL_message received = new TLRPC.TL_message();
            received.message = wire.message;
            received.media = remote;
            SharedMedia.View view = SharedMedia.open(receiver, received);
            check(view != null && view.metadata.caption.equals(caption)
                    && view.metadata.name.equals(filename) && view.media.document.size == fileBytes.length
                    && view.media.document.id == 100, "opened document preserves route and local metadata");
            remote.document.size++;
            TLRPC.TL_message substituted = new TLRPC.TL_message();
            substituted.message = wire.message;
            substituted.media = remote;
            check(SharedMedia.open(receiver, substituted) == null, "wrong ciphertext size rejected");
            remote.document.size--;

            TLRPC.TL_messages_editMessage edit = new TLRPC.TL_messages_editMessage();
            edit.peer = peer;
            edit.id = 8;
            edit.message = "Edited private caption";
            edit.friendsGramCaptionOwner = received;
            TLRPC.TL_messages_editMessage wireEdit = (TLRPC.TL_messages_editMessage) SharedMessageTransport.prepare(null, edit);
            check(wireEdit.media == null && SharedMediaCipher.decode(receiver, wireEdit.message).caption.equals(edit.message),
                    "caption edit only updates encrypted metadata");
            writeFixture(args, "caption-edit", wireEdit);

            TLRPC.TL_photo photo = new TLRPC.TL_photo();
            TLRPC.TL_photoSize size = new TLRPC.TL_photoSize();
            size.w = 240;
            size.h = 320;
            photo.sizes.add(size);
            TLRPC.TL_messageMediaPhoto photoMedia = new TLRPC.TL_messageMediaPhoto();
            photoMedia.photo = photo;
            received.message = SharedMedia.sealCaption(writer, photoMedia, input, "");
            view = SharedMedia.open(receiver, received);
            check(view != null && view.media instanceof TLRPC.TL_messageMediaPhoto
                    && view.media.photo.sizes.get(0).friendsGramDocument.id == remote.document.id
                    && Arrays.equals(view.media.photo.sizes.get(1).bytes, thumb), "photo and thumb projection");

            TLRPC.TL_documentAttributeAudio voice = new TLRPC.TL_documentAttributeAudio();
            voice.voice = true;
            voice.duration = 5;
            voice.waveform = new byte[]{3, 1, 2};
            local.document.mime_type = "audio/ogg";
            local.document.attributes.add(voice);
            received.message = SharedMedia.sealCaption(writer, local, input, "");
            view = SharedMedia.open(receiver, received);
            check(view != null && view.media.voice && view.media.document.attributes.get(1).voice
                    && Arrays.equals(view.media.document.attributes.get(1).waveform, voice.waveform), "voice projection");

            local.document.attributes.clear();
            TLRPC.TL_documentAttributeVideo video = new TLRPC.TL_documentAttributeVideo();
            video.w = 1920;
            video.h = 1080;
            video.duration = 10;
            video.supports_streaming = true;
            local.document.mime_type = "video/mp4";
            local.document.attributes.add(video);
            received.message = SharedMedia.sealCaption(writer, local, input, "");
            view = SharedMedia.open(receiver, received);
            TLRPC.DocumentAttribute playback = view == null ? null : view.media.document.attributes.get(1);
            check(view != null && view.media.video && playback.w == 1920 && playback.h == 1080
                    && !playback.supports_streaming, "video projection waits for authenticated download");

            local.document.attributes.add(new TLRPC.TL_documentAttributeAnimated());
            received.message = SharedMedia.sealCaption(writer, local, input, "animation");
            view = SharedMedia.open(receiver, received);
            check(view != null && view.media.document.attributes.get(2) instanceof TLRPC.TL_documentAttributeAnimated,
                    "encrypted MP4 animation restores animated attribute");
            video.round_message = true;
            rejects(() -> SharedMedia.sealCaption(writer, local, input, ""));
            local.document.attributes.clear();
            local.document.file_name = "private.gif";
            local.document.mime_type = "application/octet-stream";
            TLRPC.TL_documentAttributeImageSize gifDimensions = new TLRPC.TL_documentAttributeImageSize();
            gifDimensions.w = 128;
            gifDimensions.h = 96;
            local.document.attributes.add(gifDimensions);
            received.message = SharedMedia.sealCaption(writer, local, input, "");
            view = SharedMedia.open(receiver, received);
            check(view != null && "image/gif".equals(view.media.document.mime_type)
                    && view.localFileName().endsWith(".gif")
                    && view.media.document.attributes.get(1) instanceof TLRPC.TL_documentAttributeAnimated
                    && view.media.document.attributes.get(2).w == 128 && view.media.document.attributes.get(2).h == 96,
                    "local GIF retains animated MIME, cache extension, and encrypted dimensions");
            local.document.file_name = "animation";
            local.document.mime_type = "image/GIF";
            received.message = SharedMedia.sealCaption(writer, local, input, "");
            view = SharedMedia.open(receiver, received);
            check(view != null && view.localFileName().endsWith(".gif"), "extensionless GIF receives local decoder suffix");

            SharedKeyStore.testCipher = receiver;
            try {
                rejects(() -> SharedMessageTransport.prepare(null, part));
                rejects(() -> SharedMessageTransport.prepare(null, send));
            } finally {
                SharedKeyStore.testCipher = writer;
            }
        } finally {
            Files.deleteIfExists(staged);
        }
    }

    private static void checkBody(TLObject wire, String ciphertext, String plaintext, String quote, int constructor, int flags) {
        byte[] body = serialize(wire);
        SerializedData input = new SerializedData(body);
        check(input.readInt32(true) == constructor && input.readInt32(true) == flags, "wire constructor and flags");
        String rawBody = new String(body, StandardCharsets.UTF_8);
        check(rawBody.contains(ciphertext) && !rawBody.contains(plaintext) && !rawBody.contains(quote), "serialized content");
    }

    private static byte[] serialize(TLObject wire) {
        SerializedData output = new SerializedData();
        wire.serializeToStream(output);
        return output.toByteArray();
    }

    private static void writeFixture(String[] args, String name, TLObject wire) throws Exception {
        if (args.length == 1) {
            Files.write(Path.of(args[0], name + ".bin"), serialize(wire));
        }
    }

    private static void rejects(CheckedCall operation) throws Exception {
        try {
            operation.run();
            throw new AssertionError("Rejected request was accepted");
        } catch (java.security.GeneralSecurityException expected) {
            // Negative test.
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    @FunctionalInterface
    private interface CheckedCall {
        void run() throws Exception;
    }
}
