/*
* SimplePhone example using NetSIP
*
* Copyright (C) 2026 WildRogerr
*
* This file is part of NetSIP.
*
* This example demonstrates how to use the NetSIP Go library.
*
* Features:
* - SIP registration
* - Make and receive calls
* - RTP audio playback
* - Speaker control
* - Microphone control
* - Automatic conversation mode
*
**/

package main

import (
	"bufio"
	"fmt"
	"os"
	"time"

	"github.com/WildRogerr/NetSIPCore/go/netsip"
)

type SimplePhone struct {
	caller       *netsip.SIPManager
	regState     bool
	microphone   bool
	speaker      bool
	conversation bool
	answerCall   bool
	subscriber   map[string]string
	scanner      *bufio.Scanner
}

func main() {
	simplePhone := &SimplePhone{}
	menu(simplePhone)
}

func menu(simplePhone *SimplePhone) {
	caller, err := netsip.NewSIPManager()
	if err != nil {
		panic(err)
	}
	simplePhone.scanner = bufio.NewScanner(os.Stdin)
	simplePhone.regState = false
	simplePhone.microphone = true
	simplePhone.speaker = true
	simplePhone.conversation = false
	simplePhone.answerCall = false

	for {
		fmt.Println()
		fmt.Println()
		fmt.Println("  Simple Phone Menu")
		fmt.Println("---------------------------")
		fmt.Println("  1) Registration")
		fmt.Println("  2) Disconnect")
		fmt.Println("  3) Make Call")
		fmt.Println("  4) Answer")
		fmt.Println("  5) Hang Up")
		fmt.Println("  6) Stream an audio file")
		fmt.Println("---------------------------")
		fmt.Println("  7) Mute/Unmute")
		fmt.Println("  8) Microphone Off/On")
		fmt.Println("  0) Exit")
		fmt.Println("---------------------------")
		fmt.Printf("  Enter number: ")
		simplePhone.scanner.Scan()
		menuNumber := simplePhone.scanner.Text()

		switch menuNumber {
		case "1":
			fmt.Println()
			simplePhone.registration()
			fmt.Println()
		case "2":
			fmt.Println()
			simplePhone.disconnect()
			fmt.Println()
		case "3":
			fmt.Println()
			simplePhone.makeCall()
			fmt.Println()
		case "4":
			fmt.Println()
			simplePhone.answer()
			fmt.Println()
		case "5":
			fmt.Println()
			simplePhone.hangUp()
			fmt.Println()
		case "6":
			fmt.Println()
			simplePhone.streamAudio()
			fmt.Println()
		case "7":
			fmt.Println()
			simplePhone.speakerOffOn()
			fmt.Println()
		case "8":
			fmt.Println()
			simplePhone.micOffOn()
			fmt.Println()
		case "0":
			caller.Close()
			time.Sleep(time.Second)
			return
		}
	}
}

func (*SimplePhone) registration() {
	fmt.Println()
}

func (*SimplePhone) disconnect() {
	fmt.Println()
}

func (*SimplePhone) makeCall() {
	fmt.Println()
}

func (*SimplePhone) answer() {
	fmt.Println()
}

func (*SimplePhone) hangUp() {
	fmt.Println()
}

func (*SimplePhone) streamAudio() {
	fmt.Println()
}

func (*SimplePhone) speakerOffOn() {
	fmt.Println()
}

func (*SimplePhone) micOffOn() {
	fmt.Println()
}
