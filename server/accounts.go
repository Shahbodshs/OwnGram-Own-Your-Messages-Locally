package accounts

import (
	"crypto/rand"
	"crypto/sha256"
	"crypto/subtle"
	"encoding/base64"
	"encoding/json"
	"errors"
	"fmt"
	"os"
	"path/filepath"
	"regexp"
	"strings"
	"syscall"

	"golang.org/x/crypto/argon2"
)

const Path = "/var/lib/friendsgram/accounts.json"

type account struct {
	Username string
	Salt     []byte
	Hash     []byte
}

var usernamePattern = regexp.MustCompile("^[a-zA-Z0-9_]{3,32}$")
var idPattern = regexp.MustCompile("^888[0-9]{8}$")

func ID(username string) (string, error) {
	if !usernamePattern.MatchString(username) {
		return "", errors.New("use 3 to 32 letters, digits or underscores")
	}
	digest := sha256.Sum256([]byte(strings.ToLower(username)))
	var value uint64
	for _, b := range digest[:6] {
		value = value<<8 | uint64(b)
	}
	return fmt.Sprintf("888%08d", value%100000000), nil
}

func read(path string) (map[string]account, error) {
	data, err := os.ReadFile(path)
	if err != nil {
		return nil, err
	}
	var entries map[string]account
	if err := json.Unmarshal(data, &entries); err != nil {
		return nil, err
	}
	if entries == nil {
		return nil, errors.New("invalid account store")
	}
	return entries, nil
}

func Allowed(path, id string) bool {
	if !idPattern.MatchString(id) {
		return false
	}
	entries, err := read(path)
	_, exists := entries[id]
	return err == nil && exists
}

func Verify(path, id, password string) bool {
	if !idPattern.MatchString(id) || len(password) != 24 {
		return false
	}
	entries, err := read(path)
	a, exists := entries[id]
	if err != nil || !exists || len(a.Salt) != 16 || len(a.Hash) != 32 {
		return false
	}
	return subtle.ConstantTimeCompare(hash(password, a.Salt), a.Hash) == 1
}

func hash(password string, salt []byte) []byte {
	return argon2.IDKey([]byte(password), salt, 2, 19*1024, 1, 32)
}

func Add(path, username string) (string, error) {
	id, err := ID(username)
	if err != nil {
		return "", err
	}
	lock, err := os.OpenFile(path+".lock", os.O_CREATE|os.O_RDWR, 0600)
	if err != nil {
		return "", err
	}
	defer lock.Close()
	if err := syscall.Flock(int(lock.Fd()), syscall.LOCK_EX); err != nil {
		return "", err
	}
	defer syscall.Flock(int(lock.Fd()), syscall.LOCK_UN)
	entries, err := read(path)
	if err != nil {
		return "", err
	}
	if _, exists := entries[id]; exists {
		return "", errors.New("username already exists or collides with an existing account")
	}
	random := make([]byte, 34)
	if _, err := rand.Read(random); err != nil {
		return "", err
	}
	password := base64.RawURLEncoding.EncodeToString(random[:18])
	salt := random[18:]
	entries[id] = account{strings.ToLower(username), salt, hash(password, salt)}
	data, err := json.MarshalIndent(entries, "", "  ")
	if err != nil {
		return "", err
	}
	file, err := os.CreateTemp(filepath.Dir(path), ".accounts-*")
	if err != nil {
		return "", err
	}
	defer os.Remove(file.Name())
	_, writeErr := file.Write(data)
	syncErr := file.Sync()
	closeErr := file.Close()
	if err := errors.Join(writeErr, syncErr, closeErr); err != nil {
		return "", err
	}
	if err := os.Rename(file.Name(), path); err != nil {
		return "", err
	}
	return password, nil
}
