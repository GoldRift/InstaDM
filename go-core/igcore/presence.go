package igcore

import (
	"context"
	"crypto/rand"
	"encoding/json"
	"errors"
	"fmt"
	"strings"
	"sync"
	"time"

	"go.mau.fi/mautrix-meta/pkg/instameow/thrift"
	"go.mau.fi/mautrix-meta/pkg/instameow/thrift/requeststream"
	"go.mau.fi/mautrix-meta/pkg/messagix/cookies"
	"go.mau.fi/mautrix-meta/pkg/messagix/dgw"
)

// Online presence (issue #5) rides the web client's PresenceUnifiedJSON DGW
// request stream: the server pushes JSON presence updates keyed by interop
// FBID, and a contact's presence is requested by amending the stream with
// its FBID. mautrix-meta's instameow only subscribes to the typing stream,
// so this socket lives here like the captured Notes queries live in
// notes.go. Delete this file once an upstream pin ships a presence stream.
//
// Captured 2026-12-10 from the instagram.com web client (PresenceUnifiedClient,
// IGDDesktopPresenceUnifiedClientSingleton). Verified live against the stream.
const (
	presenceStreamMethod       = "PresenceUnifiedJSON"
	presenceAppID              = "936619743392459" // IG web app ID; upstream httpclient config fallback
	presenceCapabilities       = "268435466"       // VoiceIpEnabled | WebrtcEnabled | ReceivePublishWithEIMUID
	presenceAvailabilityActive = 1
	presenceAvailabilityIdle   = 2
	presencePollInterval       = 150 * time.Second
	presenceRetryInitial       = 1 * time.Second
	presenceRetryMax           = 30 * time.Second
)

// PresenceStatusActive is the presenceStatus value for an online user. The
// web client's PresenceStatus enum is {Inactive: 0, Active: 2}.
const PresenceStatusActive = 2

// PresenceUpdate is one user's presence from a PresenceUnifiedJSON frame.
type PresenceUpdate struct {
	FBID              int64
	Status            int
	LastActiveSeconds int64
}

// PresenceRequestResult confirms a presence request registration.
type PresenceRequestResult struct {
	ProtocolVersion string `json:"protocol_version"`
	Requested       int    `json:"requested"`
}

type presenceFrameWire struct {
	PresenceUpdates []presenceUpdateWire `json:"presenceUpdates"`
}

type presenceUpdateWire struct {
	UserID                flexInt64 `json:"userId"`
	PresenceStatus        int       `json:"presenceStatus"`
	LastActiveTimeSeconds flexInt64 `json:"lastActiveTimeSeconds"`
}

// parsePresenceFrame decodes one DGW request-stream frame. The second result
// reports whether the stream signalled FlowStatus Started.
func parsePresenceFrame(frame []byte) ([]PresenceUpdate, bool) {
	var payload requeststream.Payload
	if err := thrift.Unmarshal(frame, &payload); err != nil || payload.Response == nil {
		return nil, false
	}
	var updates []PresenceUpdate
	started := false
	for _, delta := range payload.Response.Delta {
		if delta.GetFlowStatus() == requeststream.FlowStatus_Started {
			started = true
		}
		if delta.Data == nil {
			continue
		}
		var wire presenceFrameWire
		if err := json.Unmarshal(delta.Data.Bytes, &wire); err != nil {
			continue
		}
		for _, update := range wire.PresenceUpdates {
			if update.UserID == 0 {
				continue
			}
			updates = append(updates, PresenceUpdate{
				FBID:              int64(update.UserID),
				Status:            update.PresenceStatus,
				LastActiveSeconds: int64(update.LastActiveTimeSeconds),
			})
		}
	}
	return updates, started
}

func presenceMutationID() string {
	var b [16]byte
	if _, err := rand.Read(b[:]); err != nil {
		return fmt.Sprintf("presence-%d", time.Now().UnixNano())
	}
	b[6] = (b[6] & 0x0f) | 0x40
	b[8] = (b[8] & 0x3f) | 0x80
	return fmt.Sprintf("%x-%x-%x-%x-%x", b[0:4], b[4:6], b[6:8], b[8:10], b[10:16])
}

func presenceThrift(payload *requeststream.Payload) []byte {
	data, err := thrift.Marshal(payload)
	if err != nil {
		return nil
	}
	return data
}

func presenceAmendment(v any) []byte {
	body, err := json.Marshal(map[string]any{"payload": v})
	if err != nil {
		return nil
	}
	return presenceThrift(&requeststream.Payload{
		Amend: &requeststream.AmendStream{Amendment: body},
	})
}

func buildPresenceContactsAmendment(fbids []int64) []byte {
	return presenceAmendment(map[string]any{
		"additionalContacts": map[string]any{"additionalContacts": fbids},
	})
}

func buildPresenceReportAmendment(mutationID string) []byte {
	return presenceAmendment(map[string]any{
		"presenceReportingAmendment": map[string]any{
			"reportingArguments": map[string]any{
				"availability": presenceAvailabilityActive,
				"capabilities": presenceCapabilities,
				"foregrounded": true,
				"mutationId":   mutationID,
			},
		},
	})
}

func buildPresenceInitPayload(mutationID string) []byte {
	body, err := json.Marshal(map[string]any{
		"appFamily":   3, // AppFamily.Instagram
		"pollingMode": 1, // BuddyListPolling
		"appId":       presenceAppID,
		"presenceReportingRequest": map[string]any{
			"capabilities": presenceCapabilities,
			"mutationId":   mutationID,
			"availability": presenceAvailabilityIdle,
		},
		"publishEncoding": 2, // PublishEncoding.Json
	})
	if err != nil {
		return nil
	}
	return presenceThrift(&requeststream.Payload{
		RequestBody: &requeststream.RequestStreamBody{Body: body},
	})
}

type presenceState struct {
	mu       sync.Mutex
	stream   *dgw.PersistentStream
	contacts map[int64]struct{}
	deviceID string
}

func newPresenceState() *presenceState {
	return &presenceState{
		contacts: make(map[int64]struct{}),
		deviceID: presenceMutationID(),
	}
}

func (c *Client) presenceStateValue() *presenceState {
	c.mu.Lock()
	defer c.mu.Unlock()
	if c.presence == nil {
		c.presence = newPresenceState()
	}
	return c.presence
}

// RequestPresence registers FBIDs to receive presence updates for and, when
// the presence stream is already open, asks the server for their current
// presence immediately. Updates arrive as "presence" events. It returns how
// many FBIDs were newly registered.
func (c *Client) RequestPresence(ctx context.Context, fbids []int64) (int, error) {
	if c == nil || c.inner == nil {
		return 0, errors.New("client is not initialized")
	}
	state := c.presenceStateValue()
	state.mu.Lock()
	var fresh []int64
	for _, fbid := range fbids {
		if fbid == 0 {
			continue
		}
		if _, known := state.contacts[fbid]; known {
			continue
		}
		state.contacts[fbid] = struct{}{}
		fresh = append(fresh, fbid)
	}
	stream := state.stream
	state.mu.Unlock()

	if len(fresh) == 0 {
		return 0, nil
	}
	if stream != nil {
		if err := c.sendPresence(ctx, stream, buildPresenceContactsAmendment(fresh)); err != nil {
			return len(fresh), err
		}
	}
	return len(fresh), nil
}

func (c *Client) sendPresence(ctx context.Context, stream *dgw.PersistentStream, payload []byte) error {
	if stream == nil || payload == nil {
		return errors.New("presence stream is not available")
	}
	return stream.SendData(ctx, payload)
}

func (c *Client) presenceContactsSnapshot() []int64 {
	state := c.presenceStateValue()
	state.mu.Lock()
	defer state.mu.Unlock()
	fbids := make([]int64, 0, len(state.contacts))
	for fbid := range state.contacts {
		fbids = append(fbids, fbid)
	}
	return fbids
}

// runPresence owns the PresenceUnifiedJSON socket beside the instameow
// sockets Watch drives. It reconnects with backoff until ctx ends; failures
// here never affect message realtime.
func (c *Client) runPresence(ctx context.Context) {
	state := c.presenceStateValue()
	go c.pollPresence(ctx, state)

	backoff := presenceRetryInitial
	for {
		if ctx.Err() != nil {
			return
		}
		if c.inner == nil || c.inner.GetHTTP() == nil {
			if sleepContext(ctx, backoff) != nil {
				return
			}
			continue
		}
		ownIGID := c.ownIGIDValue()
		if ownIGID == "" {
			if cs := c.inner.GetCookies(); cs != nil {
				ownIGID = strings.TrimSpace(cs.Get(cookies.IGCookieDSUserID))
			}
		}
		if ownIGID == "" {
			if sleepContext(ctx, backoff) != nil {
				return
			}
			continue
		}

		var sock *dgw.Socket
		sock = dgw.NewSocket(dgw.SocketOptions{
			GetCookies:     c.inner.GetCookies().String,
			Origin:         c.inner.GetEndpoint("base_url"),
			WSURL:          c.inner.GetEndpoint("dgw_streamcontroller"),
			DialOpts:       *c.inner.GetHTTP().GetWebsocketDialer(),
			Log:            c.log.With().Str("socket", "presence").Logger(),
			AppStreamGroup: "group1",
			AppID:          presenceAppID,
			UserID:         ownIGID,
			DeviceID:       state.deviceID,
			OnConnect: func(ctx context.Context, _ func(error)) error {
				return c.establishPresence(ctx, state, sock)
			},
		})
		connectedAt := time.Now()
		err := sock.Connect(ctx)
		state.mu.Lock()
		state.stream = nil
		state.mu.Unlock()
		if ctx.Err() != nil {
			return
		}
		if time.Since(connectedAt) >= stableWatchConnection {
			backoff = presenceRetryInitial
		}
		c.log.Debug().Err(err).Msg("Presence socket closed, reconnecting")
		if sleepContext(ctx, backoff) != nil {
			return
		}
		backoff *= 2
		if backoff > presenceRetryMax {
			backoff = presenceRetryMax
		}
	}
}

func (c *Client) pollPresence(ctx context.Context, state *presenceState) {
	ticker := time.NewTicker(presencePollInterval)
	defer ticker.Stop()
	for {
		select {
		case <-ctx.Done():
			return
		case <-ticker.C:
		}
		state.mu.Lock()
		stream := state.stream
		state.mu.Unlock()
		if stream == nil {
			continue
		}
		if contacts := c.presenceContactsSnapshot(); len(contacts) > 0 {
			if err := c.sendPresence(ctx, stream, buildPresenceContactsAmendment(contacts)); err != nil {
				c.log.Debug().Err(err).Msg("Presence poll amend failed")
			}
		}
	}
}

func (c *Client) establishPresence(ctx context.Context, state *presenceState, sock *dgw.Socket) error {
	params, err := json.Marshal(map[string]string{
		"x-dgw-app-XRSS-method":       presenceStreamMethod,
		"x-dgw-app-xrs-body":          "true",
		"x-dgw-app-XRS-Accept-Ack":    "RSAck",
		"x-dgw-app-XRSS-http_referer": "https://www.instagram.com/direct/",
	})
	if err != nil {
		return err
	}
	stream, err := sock.EstablishStream(ctx, dgw.StreamInit{
		Parameters:   params,
		FrameHandler: c.handlePresenceFrame,
	})
	if err != nil {
		return fmt.Errorf("establish presence stream: %w", err)
	}
	if err := c.sendPresence(ctx, stream, buildPresenceInitPayload(presenceMutationID())); err != nil {
		return fmt.Errorf("send presence init: %w", err)
	}
	// Report ACTIVE like the web client does while its Direct inbox is in
	// the foreground; the app only watches while visible or foregrounded.
	if err := c.sendPresence(ctx, stream, buildPresenceReportAmendment(presenceMutationID())); err != nil {
		return fmt.Errorf("report presence: %w", err)
	}
	// Publish the stream only after init and report succeed so concurrent
	// RequestPresence or pollPresence calls cannot amend an uninitialized stream.
	state.mu.Lock()
	state.stream = stream
	contacts := make([]int64, 0, len(state.contacts))
	for fbid := range state.contacts {
		contacts = append(contacts, fbid)
	}
	state.mu.Unlock()

	if len(contacts) > 0 {
		if err := c.sendPresence(ctx, stream, buildPresenceContactsAmendment(contacts)); err != nil {
			return fmt.Errorf("request presence contacts: %w", err)
		}
	}
	return nil
}

func (c *Client) handlePresenceFrame(_ context.Context, frame []byte) error {
	updates, _ := parsePresenceFrame(frame)
	if c.onEvent == nil {
		return nil
	}
	for _, update := range updates {
		c.onEvent(Event{
			Type:              "presence",
			ParticipantFBID:   update.FBID,
			PresenceStatus:    update.Status,
			LastActiveSeconds: update.LastActiveSeconds,
		})
	}
	return nil
}
