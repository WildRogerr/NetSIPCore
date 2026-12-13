/*
* NetSIP
*
* Go library for controlling the NetSIPCore SIP engine.
*
* Copyright (c) 2026 WildRogerr
*
* Licensed under the MIT License.
* See LICENSE file in the project root for more information.
*
**/

package netsip

import (
	"archive/tar"
	"archive/zip"
	"bufio"
	"bytes"
	"compress/gzip"
	"encoding/json"
	"fmt"
	"io"
	"net"
	"net/http"
	"os"
	"os/exec"
	"path/filepath"
	"runtime"
	"strings"
	"sync"
	"sync/atomic"
	"time"
)

const sipCoreVersion = "1.1.5"

type SIPManager struct {
	mu                    sync.RWMutex
	sipcoreLog            []string
	registering           map[string]bool
	Clients               map[string]*SIPClient
	regEvents             map[string]chan struct{}
	socketQueue           chan SocketMessage
	startManager          atomic.Bool
	LastRegistrationState atomic.Bool
	sipCoreHost           string
	sipCorePort           int
	sipcoreProcess        *exec.Cmd
	sock                  net.Conn
	processDone           chan struct{}
}

type SIPClient struct {
	Server       string `json:"server"`
	Proxy        string `json:"proxy"`
	Username     string `json:"username"`
	AuthUsername string `json:"auth_username"`
	AudioState   string `json:"audio_state"`
	MediaState   string `json:"media_state"`
	CurrentState string `json:"current_state"`
	Command      string `json:"command"`
	RemoteNumber string `json:"remote"`
	Device       string `json:"device"`
	AudioPath    string `json:"audio_path"`
}

type SIPEvent struct {
	Username   string `json:"username"`
	State      string `json:"state"`
	MediaState string `json:"media_state"`
	Remote     string `json:"remote"`
	AudioState string `json:"audio_state"`
}

type SocketMessage struct {
	Data    []byte
	Command string
}

func NewSIPManager() (*SIPManager, error) {
	sip := &SIPManager{}
	binaryPath, err := getSIPCoreBinary()
	if err != nil {
		return nil, err
	}
	cmd := exec.Command(binaryPath)
	stdout, err := cmd.StdoutPipe()
	if err != nil {
		return nil, err
	}

	cmd.Stderr = cmd.Stdout
	if err := cmd.Start(); err != nil {
		return nil, err
	}
	sip.processDone = make(chan struct{})
	sip.startManager.Store(true)
	sip.registering = make(map[string]bool)
	sip.Clients = make(map[string]*SIPClient)
	sip.regEvents = make(map[string]chan struct{})
	sip.socketQueue = make(chan SocketMessage, 100)
	sip.sipcoreProcess = cmd
	sip.LastRegistrationState.Store(false)
	sip.sipCoreHost = "127.0.0.1"
	sip.sipCorePort = 4890
	go func() {
		sip.readSIPCoreOutput(stdout)

		if err := cmd.Wait(); err != nil {
			fmt.Println("[SIPCORE] process exited:", err)
		}

		sip.startManager.Store(false)
		close(sip.processDone)
	}()
	go sip.tcpThread()
	return sip, nil
}

func getSIPCoreBinary() (string, error) {
	osName := runtime.GOOS
	arch := runtime.GOARCH
	var archiveName string

	switch {
	case osName == "windows" && arch == "amd64":
		archiveName = "NetSIPCore-" + sipCoreVersion + "-win64.zip"

	case osName == "linux" && arch == "amd64":
		archiveName = "NetSIPCore-" + sipCoreVersion + "-linux-x86_64.tar.gz"

	default:
		return "", fmt.Errorf("unsupported platform: %s/%s", osName, arch)
	}

	downloadURL := "https://github.com/WildRogerr/NetSIPCore/releases/download/v." +
		sipCoreVersion + "/" + archiveName

	cacheDir, err := os.UserCacheDir()

	if err != nil {
		return "", err
	}

	sipCoreDir := filepath.Join(cacheDir, "netsip", sipCoreVersion)

	binaryName := "NetSIPCore"

	if osName == "windows" {
		binaryName += ".exe"
	}

	binaryPath := filepath.Join(sipCoreDir, binaryName)

	if _, err := os.Stat(binaryPath); err == nil {
		return binaryPath, nil
	}

	err = os.MkdirAll(sipCoreDir, 0755)

	if err != nil {
		return "", err
	}

	resp, err := http.Get(downloadURL)

	if err != nil {
		return "", err
	}

	defer resp.Body.Close()

	if resp.StatusCode != http.StatusOK {
		return "", fmt.Errorf("GitHub download failed: HTTP %d", resp.StatusCode)
	}

	archivePath := filepath.Join(sipCoreDir, archiveName)

	archiveFile, err := os.Create(archivePath)

	if err != nil {
		return "", err
	}

	_, err = io.Copy(archiveFile, resp.Body)
	closeErr := archiveFile.Close()

	if err != nil {
		return "", err
	}
	if closeErr != nil {
		return "", closeErr
	}

	err = func() error {
		if osName == "windows" {
			zipReader, err := zip.OpenReader(archivePath)

			if err != nil {
				return err
			}

			defer zipReader.Close()

			if len(zipReader.File) == 0 {
				return fmt.Errorf("ZIP archive is empty")
			}

			zipFile := zipReader.File[0]
			source, err := zipFile.Open()

			if err != nil {
				return err
			}

			defer source.Close()

			destination, err := os.Create(binaryPath)

			if err != nil {
				return err
			}

			defer destination.Close()

			_, err = io.Copy(destination, source)

			if err != nil {
				return err
			}

		} else {
			archive, err := os.Open(archivePath)

			if err != nil {
				return err
			}

			defer archive.Close()

			gzipReader, err := gzip.NewReader(archive)

			if err != nil {
				return err
			}

			defer gzipReader.Close()

			tarReader := tar.NewReader(gzipReader)

			header, err := tarReader.Next()

			if err != nil {
				return err
			}

			if header.Typeflag != tar.TypeReg {
				return fmt.Errorf("unexpected archive entry: %s", header.Name)
			}

			destination, err := os.Create(binaryPath)

			if err != nil {
				return err
			}

			defer destination.Close()

			_, err = io.Copy(destination, tarReader)

			if err != nil {
				return err
			}

			if err = destination.Chmod(0755); err != nil {
				return err
			}
		}

		return nil
	}()

	if err != nil {
		return "", err
	}

	if err := os.Remove(archivePath); err != nil {
		return "", err
	}

	return binaryPath, nil

}

func (sip *SIPManager) readSIPCoreOutput(stdout io.Reader) {
	scanner := bufio.NewScanner(stdout)

	for scanner.Scan() {
		line := scanner.Text()

		if line == "" {
			continue
		}

		sip.sipcoreLog = append(sip.sipcoreLog, line)

		fmt.Println("[SIPCORE]", line)
	}

	if err := scanner.Err(); err != nil {
		fmt.Println("[SIPCORE] read error:", err)
	}
}

func (sip *SIPManager) tcpThread() {
	for sip.startManager.Load() {
		conn, err := sip.connectTCP()
		if err != nil {
			fmt.Println("[TCP] connection error:", err)
			time.Sleep(time.Second)
			continue
		}

		sip.sock = conn
		fmt.Println("[TCP] connected")

		done := make(chan struct{})
		readErr := make(chan error, 1)
		writeErr := make(chan error, 1)

		go func() {
			readErr <- sip.readTCP(conn)
		}()

		go func() {
			writeErr <- sip.writeTCP(conn, done)
		}()

		select {
		case err = <-readErr:
			close(done)
			conn.Close()
			<-writeErr

		case err = <-writeErr:
			close(done)
			conn.Close()
			<-readErr
		}

		sip.sock = nil

		if err != nil {
			fmt.Println("[TCP] connection lost:", err)
		}

		if sip.startManager.Load() {
			time.Sleep(time.Second)
		}
	}
}

func (sip *SIPManager) handleSIPEvent(event SIPEvent) {
	sip.mu.Lock()
	defer sip.mu.Unlock()

	client, exists := sip.Clients[event.Username]

	if !exists {
		return
	}
	if event.State == "registered" &&
		(client.CurrentState == "confirmed" ||
			client.CurrentState == "streaming" ||
			client.CurrentState == "incoming" ||
			client.CurrentState == "ringing") {

		client.AudioState = event.AudioState
		client.MediaState = event.MediaState

	} else {
		client.CurrentState = event.State
		client.MediaState = event.MediaState
		client.RemoteNumber = event.Remote
		client.AudioState = event.AudioState
	}

	if event.State == "registered" {
		regEvent, exists := sip.regEvents[event.Username]

		if exists {
			select {
			case regEvent <- struct{}{}:
			default:
			}
		}
	}
}

func (sip *SIPManager) connectTCP() (net.Conn, error) {
	address := fmt.Sprintf("%s:%d", sip.sipCoreHost, sip.sipCorePort)

	conn, err := net.Dial("tcp", address)
	if err != nil {
		return nil, err
	}

	return conn, nil
}

func (sip *SIPManager) readTCP(conn net.Conn) error {
	reader := bufio.NewReader(conn)

	for {
		msg, err := reader.ReadString('\n')
		if err != nil {
			return err
		}

		msg = strings.TrimSpace(msg)
		if msg == "" {
			continue
		}

		var event SIPEvent

		if err := json.Unmarshal([]byte(msg), &event); err != nil {
			fmt.Println("[TCP] JSON error:", err)
			continue
		}

		sip.handleSIPEvent(event)
	}
}

func (sip *SIPManager) writeTCP(conn net.Conn, done <-chan struct{}) error {
	for {
		var message SocketMessage

		select {
		case <-done:
			return nil

		case message = <-sip.socketQueue:
		}

		if _, err := io.Copy(conn, bytes.NewReader(message.Data)); err != nil {
			return err
		}

		if message.Command == "destroy" {
			sip.startManager.Store(false)
			return nil
		}
	}
}

func (sip *SIPManager) sendJSON(message any) error {
	data, err := json.Marshal(message)
	if err != nil {
		return err
	}

	var payload map[string]any
	if err := json.Unmarshal(data, &payload); err != nil {
		return err
	}

	command, _ := payload["command"].(string)

	data = append(data, '\n')

	sip.socketQueue <- SocketMessage{
		Data:    data,
		Command: command,
	}

	return nil
}

func (sip *SIPManager) SubscriberRegistration(
	server string,
	number string,
	password string,
	proxy *string,
	authUsername *string,
	waitForRegistration bool,
) {
	sip.mu.Lock()
	if sip.registering[number] {
		sip.mu.Unlock()
		fmt.Printf("⚠️ %s: Registration already in progress\n", number)
		return
	}
	sip.registering[number] = true
	sip.mu.Unlock()

	sip.LastRegistrationState.Store(false)

	sip.SubscriberDisconnect(number)

	event := make(chan struct{}, 1)

	sip.mu.Lock()
	sip.regEvents[number] = event
	sip.mu.Unlock()

	var proxyValue string
	if proxy != nil {
		proxyValue = *proxy
	}

	authUsernameValue := number
	if authUsername != nil && *authUsername != "" {
		authUsernameValue = *authUsername
	}

	type registrationMessage struct {
		Server       string `json:"server"`
		Proxy        string `json:"proxy"`
		Username     string `json:"username"`
		AuthUsername string `json:"auth_username"`
		Password     string `json:"password"`
		Command      string `json:"command"`
	}

	registrationData := registrationMessage{
		Server:       server,
		Proxy:        proxyValue,
		Username:     number,
		AuthUsername: authUsernameValue,
		Password:     password,
		Command:      "registration",
	}

	client := SIPClient{
		Server:       server,
		Proxy:        proxyValue,
		Username:     number,
		AuthUsername: authUsernameValue,
		AudioState:   "stop",
		MediaState:   "inactive",
		CurrentState: "registering",
		Command:      "registration",
	}

	sip.mu.Lock()
	sip.Clients[number] = &client
	sip.mu.Unlock()

	_ = sip.sendJSON(registrationData)

	if waitForRegistration {
		select {
		case <-event:
		case <-time.After(10 * time.Second):
			fmt.Printf("❌ %s: Registration timeout\n", number)

			sip.mu.Lock()
			delete(sip.regEvents, number)
			delete(sip.Clients, number)
			delete(sip.registering, number)
			sip.mu.Unlock()

			sip.LastRegistrationState.Store(false)
			return
		}
	}

	sip.mu.Lock()
	delete(sip.regEvents, number)
	delete(sip.registering, number)
	sip.mu.Unlock()
	sip.LastRegistrationState.Store(true)
}

func (sip *SIPManager) SubscriberDisconnect(
	number string,
) {
	sip.mu.Lock()
	client, exists := sip.Clients[number]
	if !exists {
		sip.mu.Unlock()
		return
	}
	client.Command = "disconnect"
	clientCopy := *client
	delete(sip.Clients, number)
	sip.mu.Unlock()
	sip.LastRegistrationState.Store(false)
	_ = sip.sendJSON(clientCopy)
}

func (sip *SIPManager) Call(
	number string,
	callingNumber string,
) {
	sip.mu.Lock()
	client, exists := sip.Clients[number]
	if !exists {
		sip.mu.Unlock()
		return
	}
	client.Command = "call"
	client.RemoteNumber = callingNumber
	clientCopy := *client
	sip.mu.Unlock()
	_ = sip.sendJSON(clientCopy)
}

func (sip *SIPManager) Answer(
	number string,
) {
	sip.mu.Lock()
	client, exists := sip.Clients[number]
	if !exists {
		sip.mu.Unlock()
		return
	}
	client.Command = "answer"
	clientCopy := *client
	sip.mu.Unlock()
	_ = sip.sendJSON(clientCopy)
}

func (sip *SIPManager) HangUp(
	number string,
) {
	sip.mu.Lock()
	client, exists := sip.Clients[number]
	if !exists {
		sip.mu.Unlock()
		return
	}
	client.Command = "hangup"
	clientCopy := *client
	sip.mu.Unlock()
	_ = sip.sendJSON(clientCopy)
}

func (sip *SIPManager) DeviceOff() {
	message := map[string]any{
		"command": "device_off",
	}
	_ = sip.sendJSON(message)
}

func (sip *SIPManager) DeviceOn() {
	message := map[string]any{
		"command": "device_on",
	}
	_ = sip.sendJSON(message)
}

func (sip *SIPManager) Mute(
	number string,
) {
	sip.mu.Lock()
	client, exists := sip.Clients[number]
	if !exists {
		sip.mu.Unlock()
		return
	}
	client.Command = "mute"
	client.Device = "speaker"
	clientCopy := *client
	sip.mu.Unlock()
	_ = sip.sendJSON(clientCopy)
}

func (sip *SIPManager) Unmute(
	number string,
) {
	sip.mu.Lock()
	client, exists := sip.Clients[number]
	if !exists {
		sip.mu.Unlock()
		return
	}
	client.Command = "unmute"
	client.Device = "speaker"
	clientCopy := *client
	sip.mu.Unlock()
	_ = sip.sendJSON(clientCopy)
}

func (sip *SIPManager) MicOff(
	number string,
) {
	sip.mu.Lock()
	client, exists := sip.Clients[number]
	if !exists {
		sip.mu.Unlock()
		return
	}
	client.Command = "mute"
	client.Device = "microphone"
	clientCopy := *client
	sip.mu.Unlock()
	_ = sip.sendJSON(clientCopy)
}

func (sip *SIPManager) MicOn(
	number string,
) {
	sip.mu.Lock()
	client, exists := sip.Clients[number]
	if !exists {
		sip.mu.Unlock()
		return
	}
	client.Command = "unmute"
	client.Device = "microphone"
	clientCopy := *client
	sip.mu.Unlock()
	_ = sip.sendJSON(clientCopy)
}

func (sip *SIPManager) SendAudio(
	number string,
	waveFile string,
) {
	sip.mu.Lock()
	client, exists := sip.Clients[number]
	if !exists {
		sip.mu.Unlock()
		return
	}
	client.Command = "send_audio"
	client.AudioPath = waveFile
	client.AudioState = "play"
	clientCopy := *client
	sip.mu.Unlock()
	_ = sip.sendJSON(clientCopy)
}

func (sip *SIPManager) GetClient(username string) (*SIPClient, bool) {
	sip.mu.RLock()
	defer sip.mu.RUnlock()

	client, exists := sip.Clients[username]
	if !exists {
		return nil, false
	}

	clientCopy := *client
	return &clientCopy, true
}

func (sip *SIPManager) Close() {
	message := map[string]any{
		"command": "destroy",
	}

	_ = sip.sendJSON(message)

	<-sip.processDone
}
