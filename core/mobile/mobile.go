// Package mobile exposes gomobile-compatible bindings for running anthology-dav on Android.
package mobile

import (
	"fmt"
	"sync"

	"anthology-dav/server"
)

var (
	mu       sync.Mutex
	instance *server.Instance
)

// StartServer starts the embedded Anthology HTTP/WebDAV engine on the given host and port.
// dataDir should point to Android's context.filesDir (e.g. /data/user/0/app.atlas.tv/files).
func StartServer(dataDir string, host string, port int64) error {
	return StartServerWithAuth(dataDir, host, port, "", "")
}

// StartServerWithAuth starts the embedded server and requires HTTP Basic Auth
// for requests arriving over the LAN. Loopback requests remain available to Atlas itself.
func StartServerWithAuth(dataDir string, host string, port int64, username string, password string) error {
	mu.Lock()
	defer mu.Unlock()

	if instance != nil && instance.IsRunning() {
		return nil
	}
	if host == "" {
		host = "127.0.0.1"
	}
	if port <= 0 {
		port = 8085
	}
	pubURL := ""
	if host == "127.0.0.1" || host == "localhost" {
		pubURL = fmt.Sprintf("http://127.0.0.1:%d", port)
	}

	inst, err := server.Start(server.Options{
		Host:           host,
		Port:           int(port),
		DataDir:        dataDir,
		PublicURL:      pubURL,
		AccessUsername: username,
		AccessPassword: password,
	})
	if err != nil {
		return err
	}
	instance = inst
	return nil
}

// StopServer stops the embedded Anthology server if running.
func StopServer() error {
	mu.Lock()
	inst := instance
	instance = nil
	mu.Unlock()
	if inst != nil {
		return inst.Stop()
	}
	return nil
}

// IsRunning returns true if the embedded server is currently listening.
func IsRunning() bool {
	mu.Lock()
	inst := instance
	mu.Unlock()
	return inst != nil && inst.IsRunning()
}

// GetBaseURL returns the server's primary local URL (e.g. http://127.0.0.1:8085).
func GetBaseURL() string {
	mu.Lock()
	inst := instance
	mu.Unlock()
	if inst == nil {
		return ""
	}
	return inst.BaseURL()
}

// GetLANURL returns the LAN-accessible URL when bound to 0.0.0.0.
func GetLANURL() string {
	mu.Lock()
	inst := instance
	mu.Unlock()
	if inst == nil {
		return ""
	}
	return inst.LANURL()
}
