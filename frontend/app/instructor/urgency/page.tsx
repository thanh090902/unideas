"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import toast from "react-hot-toast";
import { AlertTriangle, Bell, BellOff, Check, Wifi, WifiOff } from "lucide-react";
import { urgencyApi } from "@/lib/api/urgency";
import { apiErrorMessage } from "@/lib/axiosClient";
import { connectUrgencyAlerts } from "@/lib/ws";
import { useRequireRole } from "@/hooks/useRequireRole";
import { Button } from "@/components/ui/button";
import { Checkbox } from "@/components/ui/checkbox";
import { Skeleton } from "@/components/ui/skeleton";
import type { UrgencyQueueItemResponse, UrgentAlertMessage } from "@/lib/types";

// Urgency alert dashboard for instructors/admins - the list is fetched via REST (the source of truth);
// the realtime WebSocket banner is only to announce "something new, click to refresh the list" (never
// adding an item from the WS payload itself, to avoid WS/REST data drifting apart - see UrgencyServiceImpl.listQueue()).
export default function UrgencyDashboardPage() {
  const { ready, user } = useRequireRole(["INSTRUCTOR", "ADMIN"]);

  const [items, setItems] = useState<UrgencyQueueItemResponse[] | null>(null);
  const [onlyPending, setOnlyPending] = useState(true);
  const [acknowledgingUuid, setAcknowledgingUuid] = useState<string | null>(null);
  const [wsStatus, setWsStatus] = useState<"connecting" | "connected" | "disconnected">("disconnected");
  const [liveAlerts, setLiveAlerts] = useState<UrgentAlertMessage[]>([]);

  useEffect(() => {
    if (!ready) return;
    load();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [ready, onlyPending]);

  useEffect(() => {
    if (!ready || !user) return;
    const disconnect = connectUrgencyAlerts(
      user.uuid,
      (alert) => {
        setLiveAlerts((prev) => [alert, ...prev].slice(0, 5));
        toast(`Urgent post in "${alert.courseTitle}"`, { icon: "🚨", duration: 6000 });
        load();
      },
      setWsStatus
    );
    return disconnect;
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [ready, user?.uuid]);

  function load() {
    urgencyApi
      .queue(onlyPending)
      .then(setItems)
      .catch((err) => toast.error(apiErrorMessage(err, "Could not load the urgency queue")));
  }

  async function handleAcknowledge(id: string) {
    setAcknowledgingUuid(id);
    try {
      await urgencyApi.acknowledge(id);
      toast.success("Acknowledged");
      load();
    } catch (err) {
      toast.error(apiErrorMessage(err, "Could not acknowledge this alert"));
    } finally {
      setAcknowledgingUuid(null);
    }
  }

  if (!ready) {
    return (
      <div className="mx-auto max-w-3xl px-4 py-10 sm:px-6">
        <Skeleton className="h-64 w-full" />
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-3xl px-4 py-10 sm:px-6">
      <div className="mb-6 flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="font-display text-xl font-bold">Urgent alerts</h1>
          <p className="text-sm text-muted-foreground">Posts flagged as urgent by AI moderation across your courses.</p>
        </div>
        <div className="flex items-center gap-1.5 text-xs text-muted-foreground">
          {wsStatus === "connected" ? (
            <>
              <Wifi className="size-3.5 text-success" /> Live
            </>
          ) : wsStatus === "connecting" ? (
            <>
              <Wifi className="size-3.5 animate-pulse" /> Connecting...
            </>
          ) : (
            <>
              <WifiOff className="size-3.5" /> Offline
            </>
          )}
        </div>
      </div>

      {liveAlerts.length > 0 && (
        <div className="mb-4 flex flex-col gap-2">
          {liveAlerts.map((a, idx) => (
            <div
              key={`${a.escalationUuid}-${idx}`}
              className="flex items-start gap-2.5 rounded-lg border border-destructive/40 bg-destructive/10 px-3.5 py-2.5 text-sm"
            >
              <Bell className="mt-0.5 size-4 shrink-0 text-destructive" />
              <div>
                <p className="font-medium">{a.courseTitle}</p>
                <p className="text-xs text-muted-foreground">{a.postContentPreview}</p>
              </div>
            </div>
          ))}
        </div>
      )}

      <label className="mb-4 flex w-fit cursor-pointer items-center gap-2 text-sm">
        <Checkbox checked={onlyPending} onChange={(e) => setOnlyPending(e.target.checked)} />
        Only show unacknowledged
      </label>

      {items === null ? (
        <div className="flex flex-col gap-3">
          <Skeleton className="h-20 w-full" />
          <Skeleton className="h-20 w-full" />
        </div>
      ) : items.length === 0 ? (
        <div className="flex flex-col items-center gap-2 rounded-xl border border-dashed border-border py-16 text-center text-sm text-muted-foreground">
          <BellOff className="size-6" />
          Nothing urgent right now.
        </div>
      ) : (
        <ul className="flex flex-col gap-3">
          {items.map((item) => (
            <li key={item.uuid} className="rounded-lg border border-border p-4">
              <div className="flex flex-wrap items-start justify-between gap-2">
                <div>
                  <Link
                    href={`/courses/${item.courseUuid}/discussion`}
                    className="flex items-center gap-1.5 text-sm font-medium hover:underline"
                  >
                    <AlertTriangle className="size-3.5 text-destructive" /> {item.courseTitle}
                  </Link>
                  <p className="mt-1 text-sm text-muted-foreground">{item.postContent}</p>
                  <p className="mt-1.5 text-xs text-muted-foreground">
                    by {item.authorName} · notified {new Date(item.notifiedInstructorAt).toLocaleString()} · SLA {item.slaMinutes} min
                  </p>
                </div>
                {item.acknowledgedAt ? (
                  <span className="flex shrink-0 items-center gap-1 text-xs font-medium text-success">
                    <Check className="size-3.5" /> Acknowledged{item.acknowledgedByName ? ` by ${item.acknowledgedByName}` : ""}
                  </span>
                ) : (
                  <Button
                    type="button"
                    size="sm"
                    disabled={acknowledgingUuid === item.uuid}
                    onClick={() => handleAcknowledge(item.uuid)}
                  >
                    {acknowledgingUuid === item.uuid ? "Saving..." : "Acknowledge"}
                  </Button>
                )}
              </div>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
