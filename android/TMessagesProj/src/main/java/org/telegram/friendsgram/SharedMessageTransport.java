package org.telegram.friendsgram;

import android.content.Context;

import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;

import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public final class SharedMessageTransport {
    private static final Set<String> ROUTING_REQUESTS = new HashSet<>(Arrays.asList(
            "TL_ping", "TL_ping_delay_disconnect",
            "TL_messages_getDialogs", "TL_messages_getPinnedDialogs", "TL_messages_getPeerDialogs",
            "TL_messages_getHistory", "TL_messages_getMessages", "TL_messages_getReplies",
            "TL_messages_getDiscussionMessage", "TL_messages_getChats", "TL_messages_getFullChat",
            "TL_messages_readHistory", "TL_messages_readMessageContents", "TL_messages_readDiscussion",
            "TL_messages_deleteMessages", "TL_messages_deleteHistory", "TL_messages_receivedMessages",
            "TL_messages_setTyping", "TL_messages_getPeerSettings", "TL_messages_hidePeerSettingsBar",
            "TL_messages_createChat", "TL_messages_addChatUser", "TL_messages_deleteChatUser",
            "TL_messages_editChatAdmin", "TL_messages_editChatTitle", "TL_messages_migrateChat",
            "TL_messages_editChatDefaultBannedRights", "TL_messages_toggleDialogPin",
            "TL_messages_reorderPinnedDialogs", "TL_messages_updatePinnedMessage",
            "TL_messages_checkChatInvite", "TL_messages_importChatInvite", "TL_messages_exportChatInvite",
            "TL_messages_getExportedChatInvites", "TL_messages_getExportedChatInvite",
            "TL_messages_editExportedChatInvite", "TL_messages_getChatInviteImporters",
            "TL_messages_getCommonChats", "TL_messages_getDialogFilters", "TL_messages_getDefaultTagReactions",
            "TL_messages_getAvailableReactions", "TL_messages_getOnlines", "TL_messages_readMentions",
            "TL_messages_getAllDrafts", "TL_messages_clearAllDrafts",
            "TL_channels_getChannels", "TL_channels_getFullChannel", "TL_channels_getMessages",
            "TL_channels_getParticipants", "TL_channels_getParticipant", "TL_channels_readHistory",
            "TL_channels_deleteMessages", "TL_channels_deleteHistory", "TL_channels_readMessageContents",
            "TL_channels_createChannel", "TL_channels_editTitle", "TL_channels_inviteToChannel",
            "TL_channels_editBanned", "TL_channels_editAdmin", "TL_channels_joinChannel",
            "TL_channels_leaveChannel", "TL_channels_deleteChannel", "TL_channels_getForumTopics",
            "TL_channels_getForumTopicsByID", "TL_channels_toggleJoinToSend",
            "TL_channels_toggleJoinRequest", "TL_channels_getSendAs",
            "TL_folders_editPeerFolders", "TL_upload_getFile", "TL_upload_getFileHashes",
            "TL_account_updateStatus", "TL_account_updateUsername", "TL_account_checkUsername",
            "TL_account_updateNotifySettings", "TL_account_setPrivacy", "TL_account_resetAuthorization",
            "TL_account_resetNotifySettings", "TL_account_updateDeviceLocked",
            "TL_contacts_resolveUsername", "TL_contacts_search", "TL_contacts_block",
            "TL_contacts_unblock", "TL_contacts_deleteContacts",
            "TL_photos_getUserPhotos"));

    public static TLObject prepare(Context context, TLObject request) throws Exception {
        if (request instanceof TLRPC.TL_photos_uploadProfilePhoto) {
            TLRPC.TL_photos_uploadProfilePhoto photo = (TLRPC.TL_photos_uploadProfilePhoto) request;
            if (photo.flags != 1 || photo.fallback || photo.bot != null || photo.video != null
                    || photo.video_emoji_markup != null || !(photo.file instanceof TLRPC.TL_inputFile)
                    || !photo.file.friendsGramProfilePhoto || !"avatar.jpg".equals(photo.file.name)) {
                throw unsupported();
            }
            return request;
        }
        if (request instanceof TLRPC.TL_photos_updateProfilePhoto) {
            TLRPC.TL_photos_updateProfilePhoto photo = (TLRPC.TL_photos_updateProfilePhoto) request;
            if (photo.flags != 0 || photo.fallback || photo.bot != null || photo.id == null) throw unsupported();
            return request;
        }
        if (request instanceof TLRPC.TL_photos_deletePhotos) return request;
        if (request instanceof TLRPC.TL_upload_saveFilePart
                && ((TLRPC.TL_upload_saveFilePart) request).friendsGramProfilePhoto) return request;
        if (request instanceof TLRPC.TL_upload_saveFilePart || request instanceof TLRPC.TL_upload_saveBigFilePart) {
            GifUpload gif = request instanceof TLRPC.TL_upload_saveFilePart
                    ? ((TLRPC.TL_upload_saveFilePart) request).friendsGramGif
                    : ((TLRPC.TL_upload_saveBigFilePart) request).friendsGramGif;
            if (gif != null) return request;
            SharedMedia.Upload upload = request instanceof TLRPC.TL_upload_saveFilePart
                    ? ((TLRPC.TL_upload_saveFilePart) request).friendsGramUpload
                    : ((TLRPC.TL_upload_saveBigFilePart) request).friendsGramUpload;
            if (upload == null || upload.cipher != SharedKeyStore.require(context)) {
                throw unsupported();
            }
            return request;
        }
        if (request instanceof TLRPC.TL_messages_sendMedia) {
            TLRPC.TL_messages_sendMedia original = (TLRPC.TL_messages_sendMedia) request;
            if (!(original.media instanceof TLRPC.TL_inputMediaUploadedPhoto
                    || original.media instanceof TLRPC.TL_inputMediaUploadedDocument)
                    || original.media.ttl_seconds != 0 || original.reply_markup != null
                    || original.suggested_post != null || original.quick_reply_shortcut != null
                    || original.schedule_date != 0 || original.allow_paid_stars != 0
                    || original.ephemeralReceiverBotId != 0) {
                throw unsupported();
            }
            TLRPC.TL_messages_sendMedia wire = new TLRPC.TL_messages_sendMedia();
            TLRPC.InputFile file = original.media.file;
            GifUpload gif = file == null ? null : file.friendsGramGif;
            if (gif != null && (!(original.media instanceof TLRPC.TL_inputMediaUploadedDocument) || file.parts <= 0
                    || !(file instanceof TLRPC.TL_inputFile || file instanceof TLRPC.TL_inputFileBig)
                    || !gif.name.equals(file.name))) {
                throw unsupported();
            }
            wire.media = gif == null ? SharedMedia.opaqueInput(file) : gif.input(file, original.media.spoiler);
            wire.peer = original.peer;
            wire.random_id = original.random_id;
            wire.clear_draft = original.clear_draft;
            wire.silent = original.silent;
            wire.background = original.background;
            wire.invert_media = original.invert_media;
            wire.noforwards = original.noforwards;
            if (original.reply_to != null) {
                wire.reply_to = safeReply(original.reply_to);
                wire.flags = 1;
            }
            if (gif == null) {
                wire.message = SharedMedia.sealCaption(SharedKeyStore.require(context), original.friendsGramOriginalMedia,
                        file, original.message);
            } else {
                wire.message = original.message == null || original.message.isEmpty() ? ""
                        : SharedKeyStore.require(context).encryptText(original.message);
            }
            original.friendsGramWireCaption = wire.message;
            return wire;
        }
        if (request instanceof TLRPC.TL_messages_sendMessage) {
            TLRPC.TL_messages_sendMessage original = (TLRPC.TL_messages_sendMessage) request;
            if (original.rich_message != null || original.reply_markup != null || original.suggested_post != null
                    || original.quick_reply_shortcut != null || original.schedule_date != 0
                    || original.allow_paid_stars != 0 || original.ephemeralReceiverBotId != 0) {
                throw unsupported();
            }
            // Create a separate object so UI and retry state never supply ciphertext as plaintext.
            TLRPC.TL_messages_sendMessage wire = new TLRPC.TL_messages_sendMessage();
            wire.peer = original.peer;
            wire.random_id = original.random_id;
            wire.no_webpage = true;
            wire.silent = original.silent;
            wire.background = original.background;
            wire.clear_draft = original.clear_draft;
            wire.noforwards = original.noforwards;
            if (original.reply_to != null) {
                wire.reply_to = safeReply(original.reply_to);
                wire.flags = 1;
            }
            wire.message = SharedKeyStore.require(context).encryptText(original.message);
            original.friendsGramWireText = wire.message;
            return wire;
        }
        if (request instanceof TLRPC.TL_messages_editMessage) {
            TLRPC.TL_messages_editMessage original = (TLRPC.TL_messages_editMessage) request;
            if (original.message == null || original.media != null || original.reply_markup != null
                    || original.rich_message != null || original.schedule_date != 0
                    || original.quick_reply_shortcut_id != 0) {
                throw unsupported();
            }
            TLRPC.TL_messages_editMessage wire = new TLRPC.TL_messages_editMessage();
            wire.peer = original.peer;
            wire.id = original.id;
            wire.no_webpage = true;
            wire.flags = 1 << 11;
            SharedContentCipher cipher = SharedKeyStore.require(context);
            if (original.friendsGramCaptionOwner == null) {
                wire.message = cipher.encryptText(original.message);
            } else {
                SharedMediaCipher.Metadata previous = SharedMediaCipher.decode(cipher, original.friendsGramCaptionOwner.message);
                wire.message = SharedMediaCipher.encode(cipher, previous.withCaption(original.message));
            }
            return wire;
        }
        String method = request.getClass().getSimpleName();
        if (method.startsWith("TL_auth_") || method.startsWith("TL_help_get")
                || method.startsWith("TL_updates_get") || method.startsWith("TL_users_get")
                || method.startsWith("TL_account_get") || method.startsWith("TL_contacts_get")
                || ROUTING_REQUESTS.contains(method)) {
            return request;
        }
        throw unsupported();
    }

    public static String displayText(Context context, String text, boolean received) {
        if (SharedMediaCipher.isEnvelope(text)) {
            return SharedMedia.ERROR;
        }
        if (SharedContentCipher.isEnvelope(text)) {
            try {
                return SharedKeyStore.require(context).decryptText(text);
            } catch (Exception unavailable) {
                return "Unable to decrypt this FriendsGram message.";
            }
        }
        return received && text != null && !text.isEmpty() ? "Legacy unencrypted message" : text;
    }

    private static GeneralSecurityException unsupported() {
        return new GeneralSecurityException("This action is unavailable in the encrypted build.");
    }

    private static TLRPC.InputReplyTo safeReply(TLRPC.InputReplyTo original) throws GeneralSecurityException {
        if (!(original instanceof TLRPC.TL_inputReplyToMessage)) {
            throw unsupported();
        }
        TLRPC.TL_inputReplyToMessage_layer231 reply = new TLRPC.TL_inputReplyToMessage_layer231();
        reply.reply_to_msg_id = original.reply_to_msg_id;
        reply.top_msg_id = original.top_msg_id;
        reply.reply_to_peer_id = original.reply_to_peer_id;
        reply.flags = original.flags & 3;
        return reply;
    }
}
