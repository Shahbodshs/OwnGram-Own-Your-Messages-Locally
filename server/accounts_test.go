package accounts

import (
	"os"
	"path/filepath"
	"testing"
)

func TestProvisionedAccounts(t *testing.T) {
	path := filepath.Join(t.TempDir(), "accounts.json")
	if err := os.WriteFile(path, []byte("{}"), 0600); err != nil {
		t.Fatal(err)
	}
	id, err := ID("Alice")
	if err != nil || id != "88826798862" {
		t.Fatalf("Android username ID mismatch: %q, %v", id, err)
	}
	if Allowed(path, id) || Verify(path, id, "xxxxxxxxxxxxxxxxxxxxxxxx") {
		t.Fatal("unknown account was accepted")
	}
	password, err := Add(path, "Alice")
	if err != nil {
		t.Fatal(err)
	}
	if !Allowed(path, id) || !Verify(path, id, password) {
		t.Fatal("created account was rejected")
	}
	if Verify(path, id, "xxxxxxxxxxxxxxxxxxxxxxxx") {
		t.Fatal("incorrect password was accepted")
	}
	if _, err := Add(path, "ALICE"); err == nil {
		t.Fatal("case-insensitive duplicate was accepted")
	}
	info, err := os.Stat(path)
	if err != nil {
		t.Fatal(err)
	}
	if info.Mode().Perm() != 0600 {
		t.Fatalf("unexpected account store permissions: %v", info.Mode())
	}
	if err := os.WriteFile(path, []byte("invalid"), 0600); err != nil {
		t.Fatal(err)
	}
	if Allowed(path, id) || Verify(path, id, password) {
		t.Fatal("corrupt store did not fail closed")
	}
}
