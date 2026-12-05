package providers

import (
	"context"
	"fmt"
	"strings"
	"sync"
	"time"

	"anthology-dav/config"
)

// TMDBHomeResponse holds curated discovery carousels for the mobile/TV home screen.
type TMDBHomeResponse struct {
	Hero           *TMDBSearchResult  `json:"hero,omitempty"`
	Trending       []TMDBSearchResult `json:"trending"`
	PopularMovies  []TMDBSearchResult `json:"popular_movies"`
	PopularSeries  []TMDBSearchResult `json:"popular_series"`
	PopularAnime   []TMDBSearchResult `json:"popular_anime"`
	TopRatedMovies []TMDBSearchResult `json:"top_rated_movies"`
	TopRatedSeries []TMDBSearchResult `json:"top_rated_series"`
}

// TMDBFullDetails holds extended metadata, seasons/episodes, trailer, and TMDB recommendations.
type TMDBFullDetails struct {
	ID              int                `json:"id"`
	Type            string             `json:"type"`
	Title           string             `json:"title"`
	OriginalTitle   string             `json:"original_title"`
	Year            string             `json:"year"`
	Runtime         int                `json:"runtime,omitempty"`
	Rating          float64            `json:"rating"`
	Overview        string             `json:"overview"`
	PosterURL       string             `json:"poster_url"`
	BackdropURL     string             `json:"backdrop_url"`
	Genres          []string           `json:"genres"`
	TrailerKey      string             `json:"trailer_key,omitempty"`
	Seasons         []TMDBSeason       `json:"seasons,omitempty"`
	FirstEpisodes   []TMDBEpisode      `json:"episodes,omitempty"`
	Recommendations []TMDBSearchResult `json:"recommendations"`
}

type tmdbRawListItem struct {
	ID            int      `json:"id"`
	MediaType     string   `json:"media_type"`
	Title         string   `json:"title"`
	OrigTitle     string   `json:"original_title"`
	Name          string   `json:"name"`
	OrigName      string   `json:"original_name"`
	ReleaseDate   string   `json:"release_date"`
	FirstAirDate  string   `json:"first_air_date"`
	PosterPath    string   `json:"poster_path"`
	BackdropPath  string   `json:"backdrop_path"`
	Overview      string   `json:"overview"`
	VoteAverage   float64  `json:"vote_average"`
	OriginCountry []string `json:"origin_country"`
	GenreIDs      []int    `json:"genre_ids"`
}

func (r tmdbRawListItem) toSearchResult(forcedType string) (TMDBSearchResult, bool) {
	mType := forcedType
	if mType == "" {
		switch strings.ToLower(r.MediaType) {
		case "movie":
			mType = "movie"
		case "tv":
			mType = "series"
		default:
			if r.Title != "" || r.OrigTitle != "" {
				mType = "movie"
			} else if r.Name != "" || r.OrigName != "" {
				mType = "series"
			}
		}
	}
	if mType == "" {
		return TMDBSearchResult{}, false
	}

	title := r.Title
	orig := r.OrigTitle
	dateStr := r.ReleaseDate
	if title == "" {
		title = r.Name
	}
	if orig == "" {
		orig = r.OrigName
	}
	if dateStr == "" {
		dateStr = r.FirstAirDate
	}
	if title == "" {
		title = orig
	}
	if title == "" {
		return TMDBSearchResult{}, false
	}

	if mType == "series" {
		isJP := false
		for _, c := range r.OriginCountry {
			if strings.EqualFold(c, "JP") {
				isJP = true
				break
			}
		}
		for _, gid := range r.GenreIDs {
			if gid == 16 && isJP {
				mType = "anime"
				break
			}
		}
	}

	poster := ""
	if r.PosterPath != "" {
		poster = "https://image.tmdb.org/t/p/w500" + r.PosterPath
	}
	backdrop := ""
	if r.BackdropPath != "" {
		backdrop = "https://image.tmdb.org/t/p/w1280" + r.BackdropPath
	}

	return TMDBSearchResult{
		ID:            r.ID,
		Title:         title,
		OriginalTitle: orig,
		Year:          ExtractYear(dateStr),
		Type:          mType,
		PosterURL:     poster,
		BackdropURL:   backdrop,
		Overview:      r.Overview,
		Rating:        r.VoteAverage,
		Genres:        tmdbGenreNames(r.GenreIDs),
	}, true
}

func tmdbGenreNames(ids []int) []string {
	if len(ids) == 0 {
		return nil
	}
	seen := make(map[string]struct{}, len(ids))
	out := make([]string, 0, len(ids))
	for _, id := range ids {
		name := ""
		switch id {
		case 28, 10759:
			name = "Aksiyon"
		case 12:
			name = "Macera"
		case 16:
			name = "Animasyon"
		case 35:
			name = "Komedi"
		case 80:
			name = "Suç"
		case 99:
			name = "Belgesel"
		case 18:
			name = "Dram"
		case 10751:
			name = "Aile"
		case 14:
			name = "Fantastik"
		case 36:
			name = "Tarih"
		case 27:
			name = "Korku"
		case 9648:
			name = "Gizem"
		case 10749:
			name = "Romantik"
		case 878, 10765:
			name = "Bilim Kurgu"
		case 53:
			name = "Gerilim"
		case 10752, 10768:
			name = "Savaş"
		}
		if name != "" {
			if _, ok := seen[name]; !ok {
				seen[name] = struct{}{}
				out = append(out, name)
			}
		}
	}
	return out
}

var (
	tmdbHomeMu       sync.RWMutex
	tmdbHomeCache    *TMDBHomeResponse
	tmdbHomeExpires  time.Time
	tmdbDetailsCache = make(map[string]cachedTMDBFullDetails)
)

type cachedTMDBFullDetails struct {
	data      *TMDBFullDetails
	expiresAt time.Time
}

func fetchTMDBList(ctx context.Context, path, forcedType string) []TMDBSearchResult {
	sep := "?"
	if strings.Contains(path, "?") {
		sep = "&"
	}
	u := fmt.Sprintf("https://api.themoviedb.org/3%s%sapi_key=%s&language=tr-TR", path, sep, config.DefaultTMDBAPIKey)
	var res struct {
		Results []tmdbRawListItem `json:"results"`
	}
	if err := FetchJSON(ctx, u, nil, &res); err != nil {
		return nil
	}
	out := make([]TMDBSearchResult, 0, len(res.Results))
	for _, item := range res.Results {
		if sr, ok := item.toSearchResult(forcedType); ok {
			out = append(out, sr)
		}
	}
	return out
}

// GetTMDBHome fetches and caches curated Trending, Movie, Series, and Anime carousels.
func GetTMDBHome(ctx context.Context) (*TMDBHomeResponse, error) {
	tmdbHomeMu.RLock()
	if tmdbHomeCache != nil && time.Now().Before(tmdbHomeExpires) {
		c := tmdbHomeCache
		tmdbHomeMu.RUnlock()
		return c, nil
	}
	tmdbHomeMu.RUnlock()

	resp := &TMDBHomeResponse{}
	var wg sync.WaitGroup

	wg.Add(6)
	go func() {
		defer wg.Done()
		resp.Trending = fetchTMDBList(ctx, "/trending/all/week", "")
	}()
	go func() {
		defer wg.Done()
		resp.PopularMovies = fetchTMDBList(ctx, "/movie/popular", "movie")
	}()
	go func() {
		defer wg.Done()
		resp.PopularSeries = fetchTMDBList(ctx, "/tv/popular", "series")
	}()
	go func() {
		defer wg.Done()
		resp.PopularAnime = fetchTMDBList(ctx, "/discover/tv?with_genres=16&with_original_language=ja&sort_by=popularity.desc", "anime")
	}()
	go func() {
		defer wg.Done()
		resp.TopRatedMovies = fetchTMDBList(ctx, "/movie/top_rated", "movie")
	}()
	go func() {
		defer wg.Done()
		resp.TopRatedSeries = fetchTMDBList(ctx, "/tv/top_rated", "series")
	}()
	wg.Wait()

	for _, item := range resp.Trending {
		if item.BackdropURL != "" && item.PosterURL != "" {
			copyItem := item
			resp.Hero = &copyItem
			break
		}
	}
	if resp.Hero == nil && len(resp.PopularMovies) > 0 {
		copyItem := resp.PopularMovies[0]
		resp.Hero = &copyItem
	}

	if len(resp.Trending) == 0 && len(resp.PopularMovies) == 0 && len(resp.PopularSeries) == 0 {
		return nil, fmt.Errorf("tmdb home fetch failed")
	}

	tmdbHomeMu.Lock()
	tmdbHomeCache = resp
	tmdbHomeExpires = time.Now().Add(30 * time.Minute)
	tmdbHomeMu.Unlock()

	return resp, nil
}

// GetTMDBDetails fetches full metadata, trailer, seasons, and TMDB recommendations for a movie or show.
func GetTMDBDetails(ctx context.Context, mediaType string, tmdbID int) (*TMDBFullDetails, error) {
	if tmdbID <= 0 {
		return nil, fmt.Errorf("invalid tmdb_id %d", tmdbID)
	}
	mType := strings.ToLower(strings.TrimSpace(mediaType))
	if mType == "" {
		mType = "movie"
	}

	cacheKey := fmt.Sprintf("%s:%d", mType, tmdbID)
	tmdbHomeMu.RLock()
	if c, ok := tmdbDetailsCache[cacheKey]; ok && time.Now().Before(c.expiresAt) {
		tmdbHomeMu.RUnlock()
		return c.data, nil
	}
	tmdbHomeMu.RUnlock()

	endpoint := "movie"
	forcedRecType := "movie"
	if mType == "series" || mType == "tv" || mType == "anime" {
		endpoint = "tv"
		forcedRecType = mType
	}

	u := fmt.Sprintf(
		"https://api.themoviedb.org/3/%s/%d?api_key=%s&language=tr-TR&append_to_response=recommendations,similar,videos",
		endpoint, tmdbID, config.DefaultTMDBAPIKey,
	)

	var raw struct {
		ID            int          `json:"id"`
		Title         string       `json:"title"`
		OrigTitle     string       `json:"original_title"`
		Name          string       `json:"name"`
		OrigName      string       `json:"original_name"`
		ReleaseDate   string       `json:"release_date"`
		FirstAirDate  string       `json:"first_air_date"`
		Runtime       int          `json:"runtime"`
		EpRunTime     []int        `json:"episode_run_time"`
		VoteAverage   float64      `json:"vote_average"`
		Overview      string       `json:"overview"`
		PosterPath    string       `json:"poster_path"`
		BackdropPath  string       `json:"backdrop_path"`
		OriginCountry []string     `json:"origin_country"`
		Genres        []TMDBGenre  `json:"genres"`
		Seasons       []TMDBSeason `json:"seasons"`
		Videos        struct {
			Results []struct {
				Key      string `json:"key"`
				Site     string `json:"site"`
				Type     string `json:"type"`
				Official bool   `json:"official"`
			} `json:"results"`
		} `json:"videos"`
		Recommendations struct {
			Results []tmdbRawListItem `json:"results"`
		} `json:"recommendations"`
		Similar struct {
			Results []tmdbRawListItem `json:"results"`
		} `json:"similar"`
	}
	if err := FetchJSON(ctx, u, nil, &raw); err != nil {
		return nil, err
	}

	title := raw.Title
	orig := raw.OrigTitle
	dateStr := raw.ReleaseDate
	if title == "" {
		title = raw.Name
	}
	if orig == "" {
		orig = raw.OrigName
	}
	if dateStr == "" {
		dateStr = raw.FirstAirDate
	}

	// Fallback overview in English if tr-TR overview is empty
	overview := strings.TrimSpace(raw.Overview)
	if overview == "" {
		enU := fmt.Sprintf("https://api.themoviedb.org/3/%s/%d?api_key=%s&language=en-US", endpoint, tmdbID, config.DefaultTMDBAPIKey)
		var enRaw struct {
			Overview string `json:"overview"`
		}
		if FetchJSON(ctx, enU, nil, &enRaw) == nil && strings.TrimSpace(enRaw.Overview) != "" {
			overview = strings.TrimSpace(enRaw.Overview)
		}
	}

	runtime := raw.Runtime
	if runtime == 0 && len(raw.EpRunTime) > 0 {
		runtime = raw.EpRunTime[0]
	}

	var genres []string
	isAnim := false
	for _, g := range raw.Genres {
		if g.Name != "" {
			genres = append(genres, g.Name)
		}
		if g.ID == 16 {
			isAnim = true
		}
	}
	if endpoint == "tv" && isAnim {
		for _, c := range raw.OriginCountry {
			if strings.EqualFold(c, "JP") {
				mType = "anime"
				forcedRecType = "anime"
				break
			}
		}
	}

	trailerKey := ""
	for _, v := range raw.Videos.Results {
		if strings.EqualFold(v.Site, "YouTube") && strings.EqualFold(v.Type, "Trailer") {
			trailerKey = v.Key
			if v.Official {
				break
			}
		}
	}

	var filteredSeasons []TMDBSeason
	firstSeasonNum := 0
	for _, s := range raw.Seasons {
		if s.SeasonNumber <= 0 || s.EpisodeCount <= 0 {
			continue
		}
		if firstSeasonNum == 0 {
			firstSeasonNum = s.SeasonNumber
		}
		filteredSeasons = append(filteredSeasons, s)
	}

	var firstEps []TMDBEpisode
	if endpoint == "tv" && firstSeasonNum > 0 {
		firstEps, _ = GetTMDBSeasonEpisodes(ctx, tmdbID, firstSeasonNum)
	}

	recList := raw.Recommendations.Results
	if len(recList) == 0 {
		recList = raw.Similar.Results
	}
	recs := make([]TMDBSearchResult, 0, len(recList))
	for _, item := range recList {
		if sr, ok := item.toSearchResult(forcedRecType); ok {
			recs = append(recs, sr)
		}
	}

	poster := ""
	if raw.PosterPath != "" {
		poster = "https://image.tmdb.org/t/p/w500" + raw.PosterPath
	}
	backdrop := ""
	if raw.BackdropPath != "" {
		backdrop = "https://image.tmdb.org/t/p/w1280" + raw.BackdropPath
	}

	det := &TMDBFullDetails{
		ID:              raw.ID,
		Type:            mType,
		Title:           title,
		OriginalTitle:   orig,
		Year:            ExtractYear(dateStr),
		Runtime:         runtime,
		Rating:          raw.VoteAverage,
		Overview:        overview,
		PosterURL:       poster,
		BackdropURL:     backdrop,
		Genres:          genres,
		TrailerKey:      trailerKey,
		Seasons:         filteredSeasons,
		FirstEpisodes:   firstEps,
		Recommendations: recs,
	}

	tmdbHomeMu.Lock()
	tmdbDetailsCache[cacheKey] = cachedTMDBFullDetails{
		data:      det,
		expiresAt: time.Now().Add(30 * time.Minute),
	}
	tmdbHomeMu.Unlock()

	return det, nil
}
