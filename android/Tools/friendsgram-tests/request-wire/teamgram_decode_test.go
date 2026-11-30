package main

import (
	"os"
	"strings"
	"testing"

	"github.com/teamgram/proto/mtproto"
)

func readObject(t *testing.T, method string) mtproto.TLObject {
	t.Helper()
	data, err := os.ReadFile(method + ".bin")
	if err != nil {
		t.Fatal(err)
	}
	wire := mtproto.NewDecodeBuf(data)
	object := wire.Object()
	if wire.GetError() != nil || wire.GetOffset() != len(data) {
		t.Fatalf("could not decode %s completely: %v", method, wire.GetError())
	}
	return object
}

func TestDecodeFriendsGramRequests(t *testing.T) {
	for _, method := range []string{"private", "group"} {
		send, ok := readObject(t, method).(*mtproto.TLMessagesSendMessage)
		if !ok {
			t.Fatalf("unexpected request type for %s", method)
		}
		if !strings.HasPrefix(send.GetMessage(), "FG1:") || !send.GetNoWebpage() ||
			len(send.GetEntities()) != 0 || send.GetReplyTo().GetReplyToMsgId() != 5 ||
			send.GetReplyTo().GetQuoteText() != nil {
			t.Fatalf("unexpected text or reply fields for %s", method)
		}
		if method == "private" && send.GetPeer().GetUserId() != 1 ||
			method == "group" && send.GetPeer().GetChatId() != 3 {
			t.Fatalf("unexpected peer for %s", method)
		}
	}
	edit, ok := readObject(t, "edit").(*mtproto.TLMessagesEditMessage)
	if !ok || !strings.HasPrefix(edit.GetMessage().GetValue(), "FG1:") ||
		!edit.GetNoWebpage() || edit.GetPeer().GetChatId() != 3 ||
		edit.GetId() != 5 || len(edit.GetEntities()) != 0 {
		t.Fatal("unexpected encrypted edit")
	}
}

func TestDecodeFriendsGramMedia(t *testing.T) {
	send, ok := readObject(t, "media").(*mtproto.TLMessagesSendMedia)
	if !ok || !strings.HasPrefix(send.GetMessage(), "FGM1:") || len(send.GetMessage()) > 4000 ||
		send.GetPeer().GetChatId() != 3 || len(send.GetEntities()) != 0 {
		t.Fatal("unexpected encrypted media request")
	}
	media := send.GetMedia()
	if media.GetMimeType() != "application/x-friendsgram" || media.GetFile().GetName() != "attachment.fg" ||
		media.GetThumb() != nil || len(media.GetAttributes()) != 1 ||
		media.GetAttributes()[0].GetFileName() != "attachment.fg" {
		t.Fatal("unexpected visible attachment metadata")
	}
	edit, ok := readObject(t, "caption-edit").(*mtproto.TLMessagesEditMessage)
	if !ok || !strings.HasPrefix(edit.GetMessage().GetValue(), "FGM1:") ||
		edit.GetMedia() != nil || edit.GetId() != 8 {
		t.Fatal("unexpected encrypted caption edit")
	}
}
