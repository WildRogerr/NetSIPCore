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
	"path/filepath"
	"sync"
	"time"

	"github.com/WildRogerr/NetSIPCore/go/netsip"
)

type SimplePhone struct {
	mu           sync.RWMutex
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
	simplePhone.caller = caller
	simplePhone.subscriber = make(map[string]string)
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

func (simplePhone *SimplePhone) isRegistered() bool {
	simplePhone.mu.RLock()
	defer simplePhone.mu.RUnlock()

	return simplePhone.regState
}

func (simplePhone *SimplePhone) isAnswerCall() bool {
	simplePhone.mu.RLock()
	defer simplePhone.mu.RUnlock()

	return simplePhone.answerCall
}

func (simplePhone *SimplePhone) isConversation() bool {
	simplePhone.mu.RLock()
	defer simplePhone.mu.RUnlock()

	return simplePhone.conversation
}

func (simplePhone *SimplePhone) setCallState(answerCall, conversation bool) {
	simplePhone.mu.Lock()
	defer simplePhone.mu.Unlock()

	simplePhone.answerCall = answerCall
	simplePhone.conversation = conversation
}

func (simplePhone *SimplePhone) registration() {

	if simplePhone.regState {
		fmt.Println("Subscriber registered!")
		return
	}

	fmt.Println()
	fmt.Printf("Enter server: ")
	simplePhone.scanner.Scan()
	server := simplePhone.scanner.Text()
	fmt.Printf("Enter proxy server or skip: ")
	simplePhone.scanner.Scan()
	proxy := simplePhone.scanner.Text()
	fmt.Printf("Enter number: ")
	simplePhone.scanner.Scan()
	login := simplePhone.scanner.Text()
	fmt.Printf("Enter username or skip: ")
	simplePhone.scanner.Scan()
	username := simplePhone.scanner.Text()
	fmt.Printf("Enter password: ")
	simplePhone.scanner.Scan()
	password := simplePhone.scanner.Text()

	simplePhone.subscriber["server"] = server
	simplePhone.subscriber["proxy"] = proxy
	simplePhone.subscriber["login"] = login
	simplePhone.subscriber["username"] = username
	simplePhone.subscriber["password"] = password

	simplePhone.caller.SubscriberRegistration(server, login, password, &proxy, &username, true)

	if simplePhone.caller.LastRegistrationState.Load() {
		simplePhone.regState = true
		fmt.Println("Subscriber registered.")
		go simplePhone.ringingIndicator()
		go simplePhone.answerIndicator()
		go simplePhone.hangupIndicator()
	} else {
		fmt.Println("Registration failed.")
	}
}

func (simplePhone *SimplePhone) disconnect() {
	if !simplePhone.regState {
		fmt.Println("Subscriber disconnected.")
		return
	}
	login := simplePhone.subscriber["login"]
	simplePhone.caller.SubscriberDisconnect(login)
	simplePhone.regState = false
	simplePhone.microphone = true
	simplePhone.speaker = true
	simplePhone.conversation = false
	simplePhone.answerCall = false
}

func (simplePhone *SimplePhone) makeCall() {
	if !simplePhone.regState {
		fmt.Println("Subscriber disconnected.")
		return
	}
	if !simplePhone.conversation {
		fmt.Printf("Enter called number: ")
		simplePhone.scanner.Scan()
		login := simplePhone.subscriber["login"]
		number := simplePhone.scanner.Text()
		fmt.Printf("Calling to %s\n", number)
		simplePhone.caller.Call(login, number)
	}
}

func (simplePhone *SimplePhone) answer() {
	if !simplePhone.regState {
		fmt.Println("Subscriber disconnected.")
		return
	}
	if !simplePhone.answerCall {
		login := simplePhone.subscriber["login"]
		simplePhone.caller.Answer(login)
	}
}

func (simplePhone *SimplePhone) hangUp() {
	if !simplePhone.regState {
		fmt.Println("Subscriber disconnected.")
		return
	}
	if simplePhone.conversation {
		login := simplePhone.subscriber["login"]
		simplePhone.caller.HangUp(login)
	}
}

func (simplePhone *SimplePhone) streamAudio() {
	if !simplePhone.regState {
		fmt.Println("Subscriber disconnected.")
		return
	}
	if simplePhone.conversation {
		fmt.Printf("Enter path to wav file: ")
		simplePhone.scanner.Scan()
		wavFile, err := filepath.Abs(simplePhone.scanner.Text())
		if err != nil {
			panic(err)
		}
		wavFile = filepath.Clean(wavFile)
		login := simplePhone.subscriber["login"]
		simplePhone.caller.SendAudio(login, wavFile)
	} else {
		fmt.Println("Conversation not found.")
	}
}

func (simplePhone *SimplePhone) speakerOffOn() {
	if !simplePhone.regState {
		fmt.Println("Subscriber disconnected.")
		return
	}
	login := simplePhone.subscriber["login"]
	if simplePhone.speaker {
		simplePhone.caller.Mute(login)
		simplePhone.speaker = false
		fmt.Println("Speaker Off")
	} else {
		simplePhone.caller.Unmute(login)
		simplePhone.speaker = true
		fmt.Println("Speaker On")
	}
}

func (simplePhone *SimplePhone) micOffOn() {
	if !simplePhone.regState {
		fmt.Println("Subscriber disconnected.")
		return
	}
	login := simplePhone.subscriber["login"]
	if simplePhone.microphone {
		simplePhone.caller.MicOff(login)
		simplePhone.microphone = false
		fmt.Println("Microphone Off")
	} else {
		simplePhone.caller.MicOn(login)
		simplePhone.microphone = true
		fmt.Println("Microphone On")
	}
}

func (simplePhone *SimplePhone) ringingIndicator() {
	for simplePhone.isRegistered() {
		login := simplePhone.subscriber["login"]
		client, exists := simplePhone.caller.GetClient(login)
		if exists {
			if client.CurrentState == "incoming" ||
				client.CurrentState == "ringing" {
				remote := client.RemoteNumber
				fmt.Printf("Ringing from %s\n", remote)
			}
		}
		time.Sleep(300 * time.Millisecond)
	}
}

func (simplePhone *SimplePhone) answerIndicator() {
	for simplePhone.isRegistered() {
		if !simplePhone.isAnswerCall() {
			login := simplePhone.subscriber["login"]
			client, exists := simplePhone.caller.GetClient(login)
			if exists {
				if client.CurrentState == "confirmed" {
					remote := client.RemoteNumber
					fmt.Printf("Answer %s\n", remote)
					simplePhone.setCallState(true, true)
				}
			}
		}
		time.Sleep(300 * time.Millisecond)
	}
}

func (simplePhone *SimplePhone) hangupIndicator() {
	for simplePhone.isRegistered() {
		if simplePhone.isConversation() {
			login := simplePhone.subscriber["login"]
			client, exists := simplePhone.caller.GetClient(login)
			if exists {
				if client.CurrentState == "disconnected" {
					remote := client.RemoteNumber
					fmt.Printf("Hang Up %s\n", remote)
					simplePhone.setCallState(false, false)
				}
			}
		}
		time.Sleep(300 * time.Millisecond)
	}
}
