package igcore

import (
	"context"
	"errors"
	"strings"

	"go.mau.fi/mautrix-meta/pkg/instameow/slidetypes"
)

type AddMembersResult struct {
	ProtocolVersion string            `json:"protocol_version"`
	ThreadID        string            `json:"thread_id"`
	AddedUserIGIDs  []string          `json:"added_user_ig_ids"`
	Title           string            `json:"title,omitempty"`
	Participants    []ParticipantView `json:"participants,omitempty"`
}

type RemoveMemberResult struct {
	ProtocolVersion    string   `json:"protocol_version"`
	ThreadID           string   `json:"thread_id"`
	RemovedUserIGID    string   `json:"removed_user_ig_id"`
	RemainingUserIGIDs []string `json:"remaining_user_ig_ids,omitempty"`
	ResponseThreadID   string   `json:"response_thread_id,omitempty"`
}

type LeaveGroupResult struct {
	ProtocolVersion    string   `json:"protocol_version"`
	ThreadID           string   `json:"thread_id"`
	RemainingUserIGIDs []string `json:"remaining_user_ig_ids,omitempty"`
	ResponseThreadID   string   `json:"response_thread_id,omitempty"`
}

// AddMembers adds one or more Instagram accounts (by IG user ID) to a group
// thread.
func (c *Client) AddMembers(ctx context.Context, threadID string, userIGIDs []string) (*AddMembersResult, error) {
	if c == nil || c.inner == nil {
		return nil, errors.New("client is not initialized")
	}
	threadID = strings.TrimSpace(threadID)
	if threadID == "" {
		return nil, errors.New("thread ID is required")
	}
	request, cleanedIDs, err := buildAddMembersRequest(threadID, userIGIDs)
	if err != nil {
		return nil, err
	}
	ownFBID, err := c.bootstrap(ctx)
	if err != nil {
		return nil, err
	}

	c.rpcMu.Lock()
	response, err := c.inner.AddMembers(ctx, request)
	c.rpcMu.Unlock()
	if err != nil {
		return nil, err
	}
	if response == nil {
		return nil, errors.New("Instagram returned an empty add members response")
	}

	return newAddMembersResult(threadID, cleanedIDs, response, ownFBID), nil
}

// RemoveMember removes one account (by IG user ID) from a group thread.
// Instagram requires the viewer to hold admin permissions in the group.
func (c *Client) RemoveMember(ctx context.Context, threadID, userIGID string) (*RemoveMemberResult, error) {
	if c == nil || c.inner == nil {
		return nil, errors.New("client is not initialized")
	}
	threadID = strings.TrimSpace(threadID)
	userIGID = strings.TrimSpace(userIGID)
	if threadID == "" {
		return nil, errors.New("thread ID is required")
	}
	if userIGID == "" {
		return nil, errors.New("user IG ID is required")
	}
	if _, err := c.bootstrap(ctx); err != nil {
		return nil, err
	}

	c.rpcMu.Lock()
	response, err := c.inner.RemoveMember(ctx, buildRemoveMemberRequest(threadID, userIGID))
	c.rpcMu.Unlock()
	if err != nil {
		return nil, err
	}
	if response == nil {
		return nil, errors.New("Instagram returned an empty remove member response")
	}

	return newRemoveMemberResult(threadID, userIGID, response), nil
}

// LeaveGroup removes the viewer from a group thread.
func (c *Client) LeaveGroup(ctx context.Context, threadID string) (*LeaveGroupResult, error) {
	if c == nil || c.inner == nil {
		return nil, errors.New("client is not initialized")
	}
	threadID = strings.TrimSpace(threadID)
	if threadID == "" {
		return nil, errors.New("thread ID is required")
	}
	if _, err := c.bootstrap(ctx); err != nil {
		return nil, err
	}

	c.rpcMu.Lock()
	response, err := c.inner.LeaveGroup(ctx, buildLeaveGroupRequest(threadID))
	c.rpcMu.Unlock()
	if err != nil {
		return nil, err
	}
	if response == nil {
		return nil, errors.New("Instagram returned an empty leave group response")
	}

	return newLeaveGroupResult(threadID, response), nil
}

func buildAddMembersRequest(threadID string, userIGIDs []string) (*slidetypes.AddMembersRequest, []string, error) {
	cleaned := normalizeStringIDs(userIGIDs)
	if len(cleaned) == 0 {
		return nil, nil, errors.New("at least one user IG ID is required")
	}
	return slidetypes.MakeAddMembersRequest(threadID, cleaned...), cleaned, nil
}

func buildRemoveMemberRequest(threadID, userIGID string) *slidetypes.RemoveMemberRequest {
	return &slidetypes.RemoveMemberRequest{
		ThreadID: threadID,
		UserIGID: userIGID,
	}
}

func buildLeaveGroupRequest(threadID string) *slidetypes.LeaveThreadRequest {
	return &slidetypes.LeaveThreadRequest{
		ThreadID: threadID,
	}
}

func newAddMembersResult(threadID string, addedIDs []string, response *slidetypes.AddMembersResponse, ownFBID int64) *AddMembersResult {
	result := &AddMembersResult{
		ProtocolVersion: ProtocolVersion,
		ThreadID:        threadID,
		AddedUserIGIDs:  addedIDs,
	}
	if response != nil && response.Thread != nil {
		view := newThreadView(response.Thread, ownFBID)
		result.Title = view.Title
		result.Participants = view.Participants
	}
	return result
}

func newRemoveMemberResult(threadID, removedUserIGID string, response *slidetypes.RemoveMemberResponse) *RemoveMemberResult {
	result := &RemoveMemberResult{
		ProtocolVersion: ProtocolVersion,
		ThreadID:        threadID,
		RemovedUserIGID: removedUserIGID,
	}
	if response != nil {
		result.ResponseThreadID = response.Thread.ID
		result.RemainingUserIGIDs = memberListIGIDs(response.Thread.Users)
	}
	return result
}

func newLeaveGroupResult(threadID string, response *slidetypes.LeaveThreadResponse) *LeaveGroupResult {
	result := &LeaveGroupResult{
		ProtocolVersion: ProtocolVersion,
		ThreadID:        threadID,
	}
	if response != nil {
		result.ResponseThreadID = response.Thread.ID
		result.RemainingUserIGIDs = memberListIGIDs(response.Thread.Users)
	}
	return result
}

func memberListIGIDs(users []slidetypes.IDOnlyUser) []string {
	if len(users) == 0 {
		return nil
	}
	ids := make([]string, 0, len(users))
	seen := make(map[string]bool, len(users))
	for _, user := range users {
		id := strings.TrimSpace(user.IGID)
		if id == "" || seen[id] {
			continue
		}
		seen[id] = true
		ids = append(ids, id)
	}
	return ids
}

func normalizeStringIDs(raw []string) []string {
	if len(raw) == 0 {
		return nil
	}
	ids := make([]string, 0, len(raw))
	seen := make(map[string]bool, len(raw))
	for _, value := range raw {
		id := strings.TrimSpace(value)
		if id == "" || seen[id] {
			continue
		}
		seen[id] = true
		ids = append(ids, id)
	}
	return ids
}
