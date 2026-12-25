import { API_BASE_URL, getAccessToken } from "@/lib/axiosClient";
import type { DiscussionEventMessage, NotificationEventMessage, UrgentAlertMessage } from "@/lib/types";

// A minimal STOMP implementation over the native WebSocket - no external library (the backend uses a
// plain STOMP SimpleBroker, not SockJS, see WebSocketConfig), so hand-assembling frames is enough and
// avoids a new dependency when all that's needed is CONNECT + SUBSCRIBE + receiving MESSAGE for a single
// topic (see the CLAUDE.md section "don't add a new dependency if it can be done with what's already there").
const NULL_BYTE = "\0";

function encodeFrame(command: string, headers: Record<string, string>, body = ""): string {
  const headerLines = Object.entries(headers)
    .map(([k, v]) => `${k}:${v}`)
    .join("\n");
  return `${command}\n${headerLines}\n\n${body}${NULL_BYTE}`;
}

type ParsedFrame = { command: string; headers: Record<string, string>; body: string };

function parseFrames(raw: string): ParsedFrame[] {
  return raw
    .split(NULL_BYTE)
    .map((chunk) => chunk.replace(/^\n+/, ""))
    .filter((chunk) => chunk.trim().length > 0)
    .map((chunk) => {
      const [headerPart, ...bodyParts] = chunk.split("\n\n");
      const [command, ...headerLines] = headerPart.split("\n");
      const headers: Record<string, string> = {};
      for (const line of headerLines) {
        const idx = line.indexOf(":");
        if (idx > -1) headers[line.slice(0, idx)] = line.slice(idx + 1);
      }
      return { command, headers, body: bodyParts.join("\n\n") };
    });
}

// Shared logic for any single STOMP topic (1 CONNECT + 1 SUBSCRIBE + receiving MESSAGE) - both urgency
// alerts (connectUrgencyAlerts) and discussion events (connectDiscussionEvents) reuse this same
// function, differing only in destination and payload type. Returns a disconnect() function to clean up on unmount.
function connectStompTopic<T>(
  destination: string,
  subscriptionId: string,
  onMessage: (payload: T) => void,
  onStatusChange?: (status: "connecting" | "connected" | "disconnected") => void
): () => void {
  const token = getAccessToken();
  if (!token) return () => {};

  const wsUrl = API_BASE_URL.replace(/^http/, "ws") + "/ws";
  const socket = new WebSocket(wsUrl);
  let closedByClient = false;

  onStatusChange?.("connecting");

  socket.onopen = () => {
    socket.send(
      encodeFrame("CONNECT", {
        "accept-version": "1.2",
        "heart-beat": "0,0",
        Authorization: `Bearer ${token}`,
      })
    );
  };

  socket.onmessage = (event) => {
    const frames = parseFrames(String(event.data));
    for (const frame of frames) {
      if (frame.command === "CONNECTED") {
        onStatusChange?.("connected");
        socket.send(
          encodeFrame("SUBSCRIBE", {
            id: subscriptionId,
            destination,
          })
        );
      } else if (frame.command === "MESSAGE") {
        try {
          onMessage(JSON.parse(frame.body) as T);
        } catch {
          // Frame failed to parse - skip it, don't bring down the connection over one bad message.
        }
      } else if (frame.command === "ERROR") {
        onStatusChange?.("disconnected");
      }
    }
  };

  socket.onclose = () => {
    if (!closedByClient) onStatusChange?.("disconnected");
  };

  return () => {
    closedByClient = true;
    if (socket.readyState === WebSocket.OPEN) {
      socket.send(encodeFrame("DISCONNECT", {}));
    }
    socket.close();
  };
}

// Connects and listens for urgency alerts for one instructor over STOMP.
export function connectUrgencyAlerts(
  instructorUuid: string,
  onMessage: (alert: UrgentAlertMessage) => void,
  onStatusChange?: (status: "connecting" | "connected" | "disconnected") => void
): () => void {
  return connectStompTopic(`/topic/instructor.${instructorUuid}.urgent`, "sub-urgent", onMessage, onStatusChange);
}

// Connects and listens for a "there's a new post/comment" signal for one course (DiscussionPanel
// re-fetches via REST when it receives this, WS is only the trigger - see DiscussionEventMessage on the backend and the
// similar usage of connectUrgencyAlerts in instructor/urgency/page.tsx).
export function connectDiscussionEvents(
  courseUuid: string,
  onMessage: (event: DiscussionEventMessage) => void,
  onStatusChange?: (status: "connecting" | "connected" | "disconnected") => void
): () => void {
  return connectStompTopic(`/topic/course.${courseUuid}.discussion`, "sub-discussion", onMessage, onStatusChange);
}

// Connects and listens for personal notifications (new post/comment) for the currently logged-in user - unlike
// connectUrgencyAlerts (instructors only), anyone can use this, scoped to their own UUID.
export function connectNotifications(
  userUuid: string,
  onMessage: (event: NotificationEventMessage) => void,
  onStatusChange?: (status: "connecting" | "connected" | "disconnected") => void
): () => void {
  return connectStompTopic(`/topic/user.${userUuid}.notifications`, "sub-notifications", onMessage, onStatusChange);
}
