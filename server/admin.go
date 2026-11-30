package main

import (
	"fmt"
	"os"

	"github.com/teamgram/teamgram-server/internal/friendsgram/accounts"
)

func main() {
	if len(os.Args) != 3 || os.Args[1] != "add-user" {
		fmt.Fprintln(os.Stderr, "usage: friendsgram-admin add-user USERNAME")
		os.Exit(2)
	}
	password, err := accounts.Add(accounts.Path, os.Args[2])
	if err != nil {
		fmt.Fprintln(os.Stderr, err)
		os.Exit(1)
	}
	fmt.Printf("Username: %s\nPassword: %s\n", os.Args[2], password)
}
