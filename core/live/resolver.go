package live

import (
	"context"
	"crypto/tls"
	"fmt"
	"io"
	"net/http"
	"strings"
	"sync"
	"time"

	"anthology-dav/providers"
)

const liveStreamCacheTTL = 45 * time.Second

var verifiedLiveBackups = map[string]string{
	"trtspor":       "https://tv-trtspor1.medya.trt.com.tr/master.m3u8",
	"trtsporyildiz": "https://tv-trtspor2.medya.trt.com.tr/master.m3u8",
	"trt1":          "https://tv-trt1.medya.trt.com.tr/master.m3u8",
	"aspor":         "https://trkvz-live.ercdn.net/asportv/asportv.m3u8",
	"fbtv":          "http://1hskrdto.rocketcdn.com/fenerbahcetv.smil/playlist.m3u8",
	"tv85":          "https://tv8.daioncdn.net/tv8bucuk/tv8bucuk.m3u8?app=tv8bucuk_web&ce=3",
}

// LiveSourceInfo is returned by DiscoverChannelSources for the Web UI.
type LiveSourceInfo struct {
	Index   int    `json:"index"`
	Name    string `json:"name"`
	Title   string `json:"title"`
	Quality string `json:"quality"`
	Format  string `json:"format"`
	Alive   bool   `json:"alive"`
}

type cachedLiveResult struct {
	res       *providers.StreamResult
	expiresAt time.Time
}

// Manager coordinates Live TV catalog loading and multi-source stream resolution.
type Manager struct {
	mu          sync.RWMutex
	cache       map[string]cachedLiveResult
	probeClient *http.Client
}

// NewManager creates a new Live TV Manager.
func NewManager() *Manager {
	return &Manager{
		cache: make(map[string]cachedLiveResult),
		probeClient: &http.Client{
			Timeout: 3200 * time.Millisecond,
			Transport: &http.Transport{
				TLSClientConfig:     &tls.Config{InsecureSkipVerify: true},
				MaxIdleConns:        64,
				MaxIdleConnsPerHost: 16,
				IdleConnTimeout:     60 * time.Second,
			},
		},
	}
}

func defaultLiveHeaders() map[string]string {
	return map[string]string{
		"User-Agent": DefaultUserAgent,
		"Accept":     "*/*",
	}
}

func makeLiveEntry(name, title, rawURL string, headers map[string]string) *providers.StreamSource {
	u := strings.TrimSpace(rawURL)
	if u == "" {
		return nil
	}
	if headers == nil {
		headers = defaultLiveHeaders()
	}
	isMP4 := strings.Contains(strings.ToLower(u), ".mp4")
	format := "hls"
	isHLS := true
	if isMP4 {
		format = "mp4"
		isHLS = false
	}
	return &providers.StreamSource{
		Name:    name,
		Title:   title,
		URL:     u,
		Quality: "1080p",
		Format:  format,
		IsHLS:   isHLS,
		Headers: headers,
	}
}

func (m *Manager) probeLiveStream(ctx context.Context, src *providers.StreamSource) bool {
	if src == nil || strings.TrimSpace(src.URL) == "" {
		return false
	}
	pctx, cancel := context.WithTimeout(ctx, 3000*time.Millisecond)
	defer cancel()

	req, err := http.NewRequestWithContext(pctx, http.MethodGet, src.URL, nil)
	if err != nil {
		return false
	}
	req.Header.Set("User-Agent", DefaultUserAgent)
	for k, v := range src.Headers {
		if v != "" {
			req.Header.Set(k, v)
		}
	}

	resp, err := m.probeClient.Do(req)
	if err != nil {
		return false
	}
	defer resp.Body.Close()

	if resp.StatusCode < 200 || resp.StatusCode >= 400 {
		return false
	}

	buf := make([]byte, 512)
	n, _ := io.ReadAtLeast(resp.Body, buf, 1)
	if n == 0 {
		return false
	}
	head := strings.TrimSpace(strings.TrimPrefix(string(buf[:n]), "\xef\xbb\xbf"))
	lowerHead := strings.ToLower(head)
	if strings.Contains(lowerHead, "<html") || strings.Contains(lowerHead, "<!doctype") {
		return false
	}
	if strings.Contains(strings.ToLower(src.URL), ".m3u8") || strings.Contains(strings.ToLower(src.URL), "/sunshine/") {
		return strings.Contains(head, "#EXTM3U")
	}
	return true
}

func (m *Manager) collectCandidates(ctx context.Context, targetID string) (*Channel, []providers.StreamSource) {
	ch := FindChannel(ctx, targetID)
	chName := targetID
	if ch != nil {
		chName = ch.Name
	}

	var official []providers.StreamSource
	seen := make(map[string]bool)
	addSource := func(src *providers.StreamSource) {
		if src == nil || strings.TrimSpace(src.URL) == "" || seen[src.URL] {
			return
		}
		seen[src.URL] = true
		official = append(official, *src)
	}

	resolveMaybeYouTube := func(name, label, rawURL string) {
		if ytID := providers.ExtractYouTubeID(rawURL); ytID != "" {
			if ytSrc := providers.ExtractYouTubeInnertube(ctx, ytID); ytSrc != nil {
				ytSrc.Name = name + " · YouTube"
				ytSrc.Title = chName + " [Canlı · YouTube]"
				addSource(ytSrc)
			}
			return
		}
		addSource(makeLiveEntry(name, label, rawURL, nil))
	}

	var koolTarget, koolFallbackURL string
	isSport := false

	if ch != nil {
		if ch.StreamURL != "" && !isKoolPlaceholder(ch.StreamURL) {
			resolveMaybeYouTube("Resmi Akış", ch.Name+" [Canlı HD · Resmi]", ch.StreamURL)
		} else if isKoolPlaceholder(ch.StreamURL) {
			koolFallbackURL = ch.StreamURL
		}

		for i, bURL := range ch.Backups {
			suffix := " [Yedek Akış]"
			if len(ch.Backups) > 1 {
				suffix = fmt.Sprintf(" [Yedek Akış %d]", i+1)
			}
			resolveMaybeYouTube("Yedek", ch.Name+suffix, bURL)
		}

		for _, ns := range ch.NamedSources {
			resolveMaybeYouTube(ns.Name, fmt.Sprintf("%s [%s]", ch.Name, ns.Name), ns.URL)
		}

		verifiedKey := StripQualitySuffix(CleanKey(strings.TrimPrefix(ch.ID, "tv:")))
		if vURL, ok := verifiedLiveBackups[verifiedKey]; ok {
			addSource(makeLiveEntry("Resmi Yedek", ch.Name+" [Resmi Akış]", vURL, nil))
		}

		if koolFallbackURL != "" {
			koolTarget = GetKoolKeyByURLOrID(koolFallbackURL)
		}
		if koolTarget == "" {
			koolTarget = ExtractCanonicalKey(ch.ID)
			if !HasKoolKey(koolTarget) {
				nameKey := ExtractCanonicalKey(ch.Name)
				if HasKoolKey(nameKey) {
					koolTarget = nameKey
				}
			}
		}
		isSport = ch.IsSport
	} else {
		koolTarget = GetKoolKeyByURLOrID(targetID)
		if koolTarget == "" {
			koolTarget = ExtractCanonicalKey(targetID)
		}
		if FindSportChannelMapping(targetID) != nil {
			isSport = true
		}
	}

	// Resolve Kool.ws and Sports platforms in parallel
	var (
		wg         sync.WaitGroup
		koolList   []providers.StreamSource
		sportList  []providers.StreamSource
	)

	if koolTarget != "" || koolFallbackURL != "" {
		wg.Add(1)
		go func() {
			defer wg.Done()
			koolList = ResolveAllKoolStreams(ctx, koolTarget, chName, koolFallbackURL)
		}()
	}

	if isSport {
		wg.Add(1)
		go func() {
			defer wg.Done()
			idArg := targetID
			if ch != nil {
				idArg = ch.ID
			}
			sportList = ResolveMultiSportStreams(ctx, idArg, chName, true)
		}()
	}

	wg.Wait()

	// Order: Official streams first, then Kool.ws, then Sports platforms
	candidates := make([]providers.StreamSource, 0, len(official)+len(koolList)+len(sportList))
	candidates = append(candidates, official...)
	for _, s := range koolList {
		if s.URL != "" && !seen[s.URL] {
			seen[s.URL] = true
			candidates = append(candidates, s)
		}
	}
	for _, s := range sportList {
		if s.URL != "" && !seen[s.URL] {
			seen[s.URL] = true
			candidates = append(candidates, s)
		}
	}

	return ch, candidates
}

// ResolveChannel resolves a Live TV channel to a StreamResult (with working candidates prioritized).
// preferredSource optionally filters/prioritizes by source name substring (e.g., "kool s6", "mahsun", "resmi").
func (m *Manager) ResolveChannel(ctx context.Context, targetID, preferredSource string) (*providers.StreamResult, error) {
	pref := strings.ToLower(strings.TrimSpace(preferredSource))
	cacheKey := strings.ToLower(strings.TrimSpace(targetID)) + "|" + pref

	m.mu.RLock()
	if entry, ok := m.cache[cacheKey]; ok && time.Now().Before(entry.expiresAt) && entry.res != nil {
		res := entry.res
		m.mu.RUnlock()
		return res, nil
	}
	m.mu.RUnlock()

	_, candidates := m.collectCandidates(ctx, targetID)
	if len(candidates) == 0 {
		return nil, fmt.Errorf("live: no stream sources found for %q", targetID)
	}

	// If a specific source preference was given, move matching candidates to the front
	if pref != "" && pref != "auto" {
		var matched, rest []providers.StreamSource
		for _, c := range candidates {
			if strings.Contains(strings.ToLower(c.Name+" "+c.Title), pref) {
				matched = append(matched, c)
			} else {
				rest = append(rest, c)
			}
		}
		if len(matched) > 0 {
			candidates = append(matched, rest...)
		}
	}

	// Probe candidates in parallel (preserving relative priority order of alive vs unverified)
	aliveFlags := make([]bool, len(candidates))
	var wg sync.WaitGroup
	for i := range candidates {
		wg.Add(1)
		go func(idx int) {
			defer wg.Done()
			aliveFlags[idx] = m.probeLiveStream(ctx, &candidates[idx])
		}(i)
	}
	wg.Wait()

	var alive, fallback []providers.StreamSource
	for i, c := range candidates {
		if aliveFlags[i] {
			alive = append(alive, c)
		} else {
			fallback = append(fallback, c)
		}
	}

	ordered := append(alive, fallback...)
	res := &providers.StreamResult{
		Primary: ordered[0],
	}
	if len(ordered) > 1 {
		res.Alternates = ordered[1:]
	}

	m.mu.Lock()
	m.cache[cacheKey] = cachedLiveResult{
		res:       res,
		expiresAt: time.Now().Add(liveStreamCacheTTL),
	}
	m.mu.Unlock()

	return res, nil
}

// DiscoverChannelSources returns all resolved sources with their liveness status for the Web UI.
func (m *Manager) DiscoverChannelSources(ctx context.Context, targetID string) (*Channel, []LiveSourceInfo) {
	ch, candidates := m.collectCandidates(ctx, targetID)
	if len(candidates) == 0 {
		return ch, nil
	}

	aliveFlags := make([]bool, len(candidates))
	var wg sync.WaitGroup
	for i := range candidates {
		wg.Add(1)
		go func(idx int) {
			defer wg.Done()
			aliveFlags[idx] = m.probeLiveStream(ctx, &candidates[idx])
		}(i)
	}
	wg.Wait()

	infos := make([]LiveSourceInfo, 0, len(candidates))
	for i, c := range candidates {
		infos = append(infos, LiveSourceInfo{
			Index:   i,
			Name:    c.Name,
			Title:   c.Title,
			Quality: providers.NormalizeQuality(c.Quality),
			Format:  c.Format,
			Alive:   aliveFlags[i],
		})
	}
	return ch, infos
}
