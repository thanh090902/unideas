"use client";

import { useEffect, useRef, useState } from "react";
import Link from "next/link";
import toast from "react-hot-toast";
import { AlertTriangle, Bell, PartyPopper } from "lucide-react";
import { notificationApi } from "@/lib/api/notifications";
import { apiErrorMessage } from "@/lib/axiosClient";
import { connectNotifications } from "@/lib/ws";
import { useAuth } from "@/components/AuthProvider";
import { useClickOutside } from "@/hooks/useClickOutside";
import { cn } from "@/lib/utils";
import type { NotificationResponse } from "@/lib/types";

// A general notification bell for EVERY role (unlike "Urgent Alerts" in the Navbar, which is only for
// instructors/admins and remains the official place to track SLA/acknowledge). Here all that's needed is
// "there's a new notification + clicking it marks it read" - the list is fetched via REST, WS just pushes
// a new notification straight onto the front of the list (unlike DiscussionEventMessage - here WS carries
// the full payload to display immediately, no need to re-fetch via REST).
export function NotificationBell() {
  const { user } = useAuth();
  const [notifications, setNotifications] = useState<NotificationResponse[]>([]);
  const [unreadCount, setUnreadCount] = useState(0);
  const [open, setOpen] = useState(false);
  const ref = useRef<HTMLDivElement>(null);
  useClickOutside(ref, () => setOpen(false));

  function load() {
    notificationApi
      .list()
      .then(setNotifications)
      .catch((err) => toast.error(apiErrorMessage(err, "Could not load notifications")));
    notificationApi.unreadCount().then((r) => setUnreadCount(r.count));
  }

  useEffect(() => {
    if (!user) return;
    load();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [user?.uuid]);

  useEffect(() => {
    if (!user) return;
    const disconnect = connectNotifications(user.uuid, (event) => {
      setUnreadCount((c) => c + 1);
      setNotifications((prev) =>
        [
          {
            uuid: event.notificationUuid,
            type: event.type,
            isUrgent: event.isUrgent,
            previewText: event.previewText,
            courseUuid: event.courseUuid,
            courseTitle: event.courseTitle,
            postUuid: event.postUuid,
            triggeredByName: "",
            createdAt: new Date().toISOString(),
            readAt: null,
          },
          ...prev,
        ].slice(0, 50)
      );

      if (event.isUrgent) {
        toast(`Urgent activity in "${event.courseTitle}"`, { icon: "🚨", duration: 6000 });
      } else if (event.type === "POST_FLAGGED") {
        toast(`Inappropriate content flagged in "${event.courseTitle}"`, { icon: "⚠️", duration: 6000 });
      } else if (event.type === "CHEER") {
        toast(`${event.previewText} (${event.courseTitle})`, { icon: "🎉", duration: 6000 });
      }
    });
    return disconnect;
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [user?.uuid]);

  async function handleOpenNotification(n: NotificationResponse) {
    setOpen(false);
    if (n.readAt) return;
    try {
      await notificationApi.markRead(n.uuid);
      setNotifications((prev) => prev.map((x) => (x.uuid === n.uuid ? { ...x, readAt: new Date().toISOString() } : x)));
      setUnreadCount((c) => Math.max(0, c - 1));
    } catch {
      // A one-off mark-read failure must not block navigation - the user still wants to view the post.
    }
  }

  async function handleMarkAllRead() {
    try {
      await notificationApi.markAllRead();
      setNotifications((prev) => prev.map((n) => ({ ...n, readAt: n.readAt ?? new Date().toISOString() })));
      setUnreadCount(0);
    } catch (err) {
      toast.error(apiErrorMessage(err, "Could not mark all as read"));
    }
  }

  if (!user) return null;

  const hasUrgentUnread = notifications.some((n) => n.isUrgent && !n.readAt);

  function notificationLabel(n: NotificationResponse) {
    switch (n.type) {
      case "NEW_POST":
        return `New post in ${n.courseTitle}`;
      case "NEW_COMMENT":
        return `New comment in ${n.courseTitle}`;
      case "POST_FLAGGED":
        return `Inappropriate content flagged in ${n.courseTitle}`;
      case "CHEER":
        return `Cheer from your instructor in ${n.courseTitle}`;
    }
  }

  return (
    <div className="relative" ref={ref}>
      <button
        type="button"
        onClick={() => setOpen((v) => !v)}
        aria-label="Notifications"
        className={cn(
          "relative flex size-9 items-center justify-center rounded-full hover:bg-muted",
          hasUrgentUnread && "animate-bell-shake text-destructive"
        )}
      >
        <Bell className="size-4.5" />
        {unreadCount > 0 && (
          <span
            className={cn(
              "absolute -right-0.5 -top-0.5 flex size-4.5 items-center justify-center rounded-full text-[10px] font-bold text-white",
              hasUrgentUnread ? "bg-destructive" : "bg-primary"
            )}
          >
            {unreadCount > 9 ? "9+" : unreadCount}
          </span>
        )}
      </button>

      {open && (
        <div className="absolute right-0 top-12 w-80 rounded-xl border border-border bg-card p-1.5 shadow-lg">
          <div className="flex items-center justify-between px-3 py-2">
            <p className="text-sm font-semibold">Notifications</p>
            {unreadCount > 0 && (
              <button type="button" onClick={handleMarkAllRead} className="text-xs text-primary hover:underline">
                Mark all read
              </button>
            )}
          </div>
          <div className="my-1 h-px bg-border" />
          <div className="max-h-96 overflow-y-auto">
            {notifications.length === 0 ? (
              <p className="px-3 py-6 text-center text-sm text-muted-foreground">No notifications yet.</p>
            ) : (
              notifications.map((n) => (
                <Link
                  key={n.uuid}
                  href={`/courses/${n.courseUuid}/discussion`}
                  onClick={() => handleOpenNotification(n)}
                  className={cn(
                    "flex items-start gap-2.5 rounded-lg px-3 py-2.5 text-sm hover:bg-muted",
                    !n.readAt && "bg-accent/40"
                  )}
                >
                  <span
                    className={cn(
                      "mt-1.5 size-1.5 shrink-0 rounded-full",
                      n.readAt ? "bg-transparent" : n.isUrgent || n.type === "POST_FLAGGED" ? "bg-destructive" : "bg-primary"
                    )}
                  />
                  <div>
                    <p
                      className={cn(
                        "flex items-center gap-1 font-medium",
                        !n.readAt && "font-semibold",
                        n.type === "POST_FLAGGED" && "text-destructive",
                        n.type === "CHEER" && "text-success"
                      )}
                    >
                      {n.type === "POST_FLAGGED" && <AlertTriangle className="size-3.5 shrink-0" />}
                      {n.type === "CHEER" && <PartyPopper className="size-3.5 shrink-0" />}
                      {notificationLabel(n)}
                    </p>
                    <p className="line-clamp-2 text-xs text-muted-foreground">{n.previewText}</p>
                  </div>
                </Link>
              ))
            )}
          </div>
        </div>
      )}
    </div>
  );
}
