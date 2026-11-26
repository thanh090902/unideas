import { API_BASE_URL, getAccessToken } from "@/lib/axiosClient";
import type { DiscussionEventMessage, NotificationEventMessage, UrgentAlertMessage } from "@/lib/types";

// STOMP toi thieu tren native WebSocket - khong dung thu vien ngoai (backend dung SimpleBroker
// thuan STOMP, khong SockJS, xem WebSocketConfig) nen tu ghep frame la du, tranh them dependency
// moi khi chi can CONNECT + SUBSCRIBE + nhan MESSAGE cho 1 topic duy nhat (xem CLAUDE.md muc "khong
// tu y them dependency neu lam duoc bang cai da co").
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

// Phan dung chung cho moi topic STOMP don le (1 CONNECT + 1 SUBSCRIBE + nhan MESSAGE) - ca canh bao
// khan cap (connectUrgencyAlerts) lan su kien discussion (connectDiscussionEvents) deu dung lai
// ham nay, chi khac destination va kieu payload. Tra ve ham disconnect() de don dep khi unmount.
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
          // Frame khong parse duoc - bo qua, khong lam sap ket noi vi 1 message loi.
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

// Ket noi va lang nghe canh bao khan cap cua 1 giang vien qua STOMP.
export function connectUrgencyAlerts(
  instructorUuid: string,
  onMessage: (alert: UrgentAlertMessage) => void,
  onStatusChange?: (status: "connecting" | "connected" | "disconnected") => void
): () => void {
  return connectStompTopic(`/topic/instructor.${instructorUuid}.urgent`, "sub-urgent", onMessage, onStatusChange);
}

// Ket noi va lang nghe tin hieu "co bai/comment moi" cua 1 khoa hoc (DiscussionPanel goi lai REST
// khi nhan duoc, WS chi la trigger - xem DiscussionEventMessage o backend va cach dung tuong tu
// cua connectUrgencyAlerts trong instructor/urgency/page.tsx).
export function connectDiscussionEvents(
  courseUuid: string,
  onMessage: (event: DiscussionEventMessage) => void,
  onStatusChange?: (status: "connecting" | "connected" | "disconnected") => void
): () => void {
  return connectStompTopic(`/topic/course.${courseUuid}.discussion`, "sub-discussion", onMessage, onStatusChange);
}

// Ket noi va lang nghe thong bao ca nhan (bai/comment moi) cua chinh user dang dang nhap - khac
// connectUrgencyAlerts (chi danh cho giang vien) o cho ai cung dung duoc, scope theo UUID cua chinh ho.
export function connectNotifications(
  userUuid: string,
  onMessage: (event: NotificationEventMessage) => void,
  onStatusChange?: (status: "connecting" | "connected" | "disconnected") => void
): () => void {
  return connectStompTopic(`/topic/user.${userUuid}.notifications`, "sub-notifications", onMessage, onStatusChange);
}
