package igcore

import (
	"context"
	"strings"
	"testing"
	"time"

	"go.mau.fi/mautrix-meta/pkg/instameow"
	"go.mau.fi/mautrix-meta/pkg/instameow/slidetypes"
	"go.mau.fi/util/jsontime"
)

func TestBuildMembershipRequests(t *testing.T) {
	addReq, ids, err := buildAddMembersRequest("thread-1", []string{" 1001 ", "", "1002", "1001"})
	if err != nil {
		t.Fatalf("buildAddMembersRequest: %v", err)
	}
	if addReq.ThreadID != "thread-1" {
		t.Errorf("add thread_fbid = %q, want thread-1", addReq.ThreadID)
	}
	if len(ids) != 2 || ids[0] != "1001" || ids[1] != "1002" {
		t.Errorf("cleaned ids = %v, want [1001 1002]", ids)
	}
	if len(addReq.UserIGIDs) != 2 || addReq.UserIGIDs[0] != "1001" || addReq.UserIGIDs[1] != "1002" {
		t.Errorf("request user_igids = %v, want [1001 1002]", addReq.UserIGIDs)
	}

	removeReq := buildRemoveMemberRequest("thread-1", "1002")
	if removeReq.ThreadID != "thread-1" || removeReq.UserIGID != "1002" {
		t.Errorf("remove request = %+v", removeReq)
	}

	leaveReq := buildLeaveGroupRequest("thread-1")
	if leaveReq.ThreadID != "thread-1" {
		t.Errorf("leave request = %+v", leaveReq)
	}
}

func TestNormalizeMembershipResults(t *testing.T) {
	addRes := newAddMembersResult("thread-1", []string{"1002"}, &slidetypes.AddMembersResponse{
		Thread: &slidetypes.ThreadInfo{
			ID:          "thread-1",
			IsGroup:     true,
			ThreadTitle: "Design crew",
			Users: []*slidetypes.User{
				{ID: "1001", InteropMessagingUserFBID: 111, Username: "me", FullName: "Alex Rivera"},
				{ID: "1002", InteropMessagingUserFBID: 222, Username: "maya", FullName: "Maya Chen"},
			},
		},
	}, 111)
	if addRes.ProtocolVersion != ProtocolVersion {
		t.Errorf("protocol_version = %q", addRes.ProtocolVersion)
	}
	if addRes.ThreadID != "thread-1" || addRes.Title != "Design crew" {
		t.Errorf("add result = %+v", addRes)
	}
	if len(addRes.AddedUserIGIDs) != 1 || addRes.AddedUserIGIDs[0] != "1002" {
		t.Errorf("added_user_ig_ids = %v", addRes.AddedUserIGIDs)
	}
	if len(addRes.Participants) != 2 || !addRes.Participants[0].IsViewer || addRes.Participants[1].IGID != "1002" {
		t.Errorf("participants = %+v", addRes.Participants)
	}

	removeRes := newRemoveMemberResult("thread-1", "1002", &slidetypes.RemoveMemberResponse{
		Thread: slidetypes.MemberListThread{
			ID: "thread-1",
			Users: []slidetypes.IDOnlyUser{
				{IGID: "1001"},
				{IGID: "1003"},
			},
		},
	})
	if removeRes.RemovedUserIGID != "1002" || removeRes.ResponseThreadID != "thread-1" {
		t.Errorf("remove result = %+v", removeRes)
	}
	if len(removeRes.RemainingUserIGIDs) != 2 || removeRes.RemainingUserIGIDs[0] != "1001" || removeRes.RemainingUserIGIDs[1] != "1003" {
		t.Errorf("remaining_user_ig_ids = %v", removeRes.RemainingUserIGIDs)
	}

	leaveRes := newLeaveGroupResult("thread-1", &slidetypes.LeaveThreadResponse{
		Thread: slidetypes.MemberListThread{
			ID: "thread-1",
			Users: []slidetypes.IDOnlyUser{
				{IGID: "1003"},
			},
		},
	})
	if leaveRes.ThreadID != "thread-1" || leaveRes.ResponseThreadID != "thread-1" {
		t.Errorf("leave result = %+v", leaveRes)
	}
	if len(leaveRes.RemainingUserIGIDs) != 1 || leaveRes.RemainingUserIGIDs[0] != "1003" {
		t.Errorf("leave remaining_user_ig_ids = %v", leaveRes.RemainingUserIGIDs)
	}
}

func TestMembershipValidation(t *testing.T) {
	var nilClient *Client
	if _, err := nilClient.AddMembers(context.Background(), "t", []string{"1"}); err == nil || !strings.Contains(err.Error(), "client is not initialized") {
		t.Errorf("nil client add error = %v", err)
	}
	if _, err := nilClient.RemoveMember(context.Background(), "t", "1"); err == nil || !strings.Contains(err.Error(), "client is not initialized") {
		t.Errorf("nil client remove error = %v", err)
	}
	if _, err := nilClient.LeaveGroup(context.Background(), "t"); err == nil || !strings.Contains(err.Error(), "client is not initialized") {
		t.Errorf("nil client leave error = %v", err)
	}

	client := &Client{inner: &instameow.Client{}}
	if _, err := client.AddMembers(context.Background(), "", []string{"1"}); err == nil || !strings.Contains(err.Error(), "thread ID is required") {
		t.Errorf("empty thread add error = %v", err)
	}
	if _, err := client.AddMembers(context.Background(), "t", []string{" ", ""}); err == nil || !strings.Contains(err.Error(), "user IG ID") {
		t.Errorf("empty users add error = %v", err)
	}
	if _, err := client.RemoveMember(context.Background(), "", "1"); err == nil || !strings.Contains(err.Error(), "thread ID is required") {
		t.Errorf("empty thread remove error = %v", err)
	}
	if _, err := client.RemoveMember(context.Background(), "t", " "); err == nil || !strings.Contains(err.Error(), "user IG ID is required") {
		t.Errorf("empty user remove error = %v", err)
	}
	if _, err := client.LeaveGroup(context.Background(), " "); err == nil || !strings.Contains(err.Error(), "thread ID is required") {
		t.Errorf("empty thread leave error = %v", err)
	}
}

func TestThreadDetailAdminMetadata(t *testing.T) {
	thread := &slidetypes.ThreadInfo{
		ID:           "group-1",
		IsGroup:      true,
		ThreadTitle:  "Design crew",
		ViewerID:     "ig-viewer",
		Viewer:       &slidetypes.User{ID: "ig-viewer", InteropMessagingUserFBID: 111, FullName: "Alex"},
		AdminUserIDs: []string{"ig-viewer", "ig-maya"},
		Users: []*slidetypes.User{
			{ID: "ig-maya", InteropMessagingUserFBID: 222, FullName: "Maya"},
			{ID: "ig-dev", InteropMessagingUserFBID: 333, FullName: "Dev"},
		},
	}

	detail := newThreadDetailView(thread, 111, 20)
	if !detail.ViewerIsAdmin {
		t.Error("viewer_is_admin = false, want true")
	}
	if len(detail.AdminUserIDs) != 2 || detail.AdminUserIDs[0] != "ig-viewer" || detail.AdminUserIDs[1] != "ig-maya" {
		t.Errorf("admin_user_ids = %v, want [ig-viewer ig-maya]", detail.AdminUserIDs)
	}
	if !detail.Thread.Participants[0].IsAdmin || detail.Thread.Participants[1].IsAdmin {
		t.Errorf("participant admin flags = %+v", detail.Thread.Participants)
	}

	nonAdminThread := &slidetypes.ThreadInfo{
		ID:           "group-2",
		IsGroup:      true,
		ThreadTitle:  "Supper club",
		ViewerID:     "ig-viewer",
		AdminUserIDs: []string{"ig-maya"},
		Users: []*slidetypes.User{
			{ID: "ig-maya", InteropMessagingUserFBID: 222, FullName: "Maya"},
		},
	}
	nonAdminDetail := newThreadDetailView(nonAdminThread, 111, 20)
	if nonAdminDetail.ViewerIsAdmin {
		t.Error("viewer_is_admin = true, want false")
	}
	if len(nonAdminDetail.AdminUserIDs) != 1 || nonAdminDetail.AdminUserIDs[0] != "ig-maya" {
		t.Errorf("admin_user_ids = %v, want [ig-maya]", nonAdminDetail.AdminUserIDs)
	}
}

func TestHandleDeltaMembershipAndAdminEvents(t *testing.T) {
	client, events := newEventCapture()
	ts := jsontime.UnixMilliString{Time: time.UnixMilli(1_700_000_005_000)}

	client.handleEvent(&slidetypes.Delta{
		TypeName:   "SlideUQPPParticipantsAddedToGroupThread",
		ThreadIGID: "group-1",
		UQSeqID:    101,
		Data: &slidetypes.ParticipantJoinEvent{
			Message: &slidetypes.Message{
				MessageID:   "mid.join",
				SenderFBID:  222,
				ThreadFBID:  "group-1",
				TimestampMS: ts,
				Content: slidetypes.MessageContentWrapper{
					TypeName: "SlideMessageAdminText",
					Content:  &slidetypes.MessageContentText{TextBody: "Maya added Dev."},
				},
			},
			Thread: slidetypes.AsThread[slidetypes.ParticipantsOnlyThread]{
				AsIGDirectThread: &slidetypes.ParticipantsOnlyThread{
					ID:          "group-1",
					ThreadTitle: "Design crew",
					Users: []*slidetypes.User{
						{ID: "ig-dev", InteropMessagingUserFBID: 333, Username: "dev", FullName: "Dev Patel"},
					},
				},
			},
		},
	})

	client.handleEvent(&slidetypes.Delta{
		TypeName:   "SlideUQPPParticipantLeftGroupThread",
		ThreadIGID: "group-1",
		UQSeqID:    102,
		Data: &slidetypes.ParticipantLeaveEvent{
			ActorFBID:           222,
			LeftParticipantFBID: 333,
			ViewerFBID:          111,
			Message: &slidetypes.Message{
				MessageID:   "mid.leave",
				SenderFBID:  222,
				ThreadFBID:  "group-1",
				TimestampMS: ts,
				Content: slidetypes.MessageContentWrapper{
					TypeName: "SlideMessageAdminText",
					Content:  &slidetypes.MessageContentText{TextBody: "Maya removed Dev."},
				},
			},
		},
	})

	client.handleEvent(&slidetypes.Delta{
		TypeName:   "SlideUQPPGenericMapAdminsKeyMutation",
		ThreadIGID: "group-1",
		UQSeqID:    103,
		Data: &slidetypes.AdminChangeEvent{
			AdminIGIDs: []string{"ig-viewer", "ig-maya"},
		},
	})

	if len(*events) != 3 {
		t.Fatalf("emitted %d events, want 3", len(*events))
	}

	join := (*events)[0]
	if join.Type != "member.join" || join.ThreadID != "group-1" || join.Message == nil || join.Message.ID != "mid.join" {
		t.Errorf("join event = %+v", join)
	}
	if len(join.Participants) != 1 || join.Participants[0].IGID != "ig-dev" || join.Participants[0].FBID != 333 {
		t.Errorf("join participants = %+v", join.Participants)
	}

	leave := (*events)[1]
	if leave.Type != "member.leave" || leave.ParticipantFBID != 333 || leave.FromViewer {
		t.Errorf("leave event = %+v", leave)
	}
	if leave.Message == nil || leave.Message.ID != "mid.leave" {
		t.Errorf("leave message = %+v", leave.Message)
	}

	admin := (*events)[2]
	if admin.Type != "admin.change" || len(admin.AdminUserIDs) != 2 || admin.AdminUserIDs[0] != "ig-viewer" {
		t.Errorf("admin event = %+v", admin)
	}
}
