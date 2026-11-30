package none

import (
	"context"

	"github.com/teamgram/proto/mtproto"
	"github.com/teamgram/teamgram-server/internal/friendsgram/accounts"
	"github.com/teamgram/teamgram-server/pkg/code/conf"
)

type noneVerifyCode struct{}

func New(_ *conf.SmsVerifyCodeConfig) *noneVerifyCode { return &noneVerifyCode{} }

func (*noneVerifyCode) SendSmsVerifyCode(_ context.Context, phone, _, _ string) (string, error) {
	if !accounts.Allowed(accounts.Path, phone) {
		return "", mtproto.ErrPhoneCodeInvalid
	}
	return phone, nil
}

func (*noneVerifyCode) VerifySmsCode(_ context.Context, _, password, phone string) error {
	if !accounts.Verify(accounts.Path, phone, password) {
		return mtproto.ErrPhoneCodeInvalid
	}
	return nil
}
