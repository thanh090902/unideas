"use client";

import { useEffect, useMemo, useRef, useState, use as usePromise } from "react";
import { useRouter } from "next/navigation";
import toast from "react-hot-toast";
import { CheckCircle2, Circle, Lock, Loader2, Award } from "lucide-react";
import { coursesApi } from "@/lib/api/courses";
import { videosApi } from "@/lib/api/videos";
import { apiErrorMessage } from "@/lib/axiosClient";
import { useRequireRole } from "@/hooks/useRequireRole";
import { Progress } from "@/components/ui/progress";
import { Skeleton } from "@/components/ui/skeleton";
import { cn, formatDuration } from "@/lib/utils";
import type { CourseVideoResponse } from "@/lib/types";

// How many seconds must pass between progress reports to the server -
// avoids flooding the API (timeupdate fires ~4x/sec).
const REPORT_INTERVAL_SECONDS = 8;

export default function LearnPage({ params }: { params: Promise<{ uuid: string }> }) {
  const { uuid } = usePromise(params);
  const { ready } = useRequireRole(["STUDENT"]);
  const router = useRouter();

  const [courseTitle, setCourseTitle] = useState("");
  const [videos, setVideos] = useState<CourseVideoResponse[]>([]);
  const [activeVideoId, setActiveVideoId] = useState<number | null>(null);
  const [progressPercent, setProgressPercent] = useState(0);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [completedVideoIds, setCompletedVideoIds] = useState<Set<number>>(new Set());

  const lastReportedSecond = useRef(0);
  const wasCompleted = useRef(false);

  useEffect(() => {
    if (!ready) return;
    let cancelled = false;

    Promise.all([coursesApi.detail(uuid), videosApi.list(uuid)])
      .then(([course, videoList]) => {
        if (cancelled) return;
        setCourseTitle(course.title);
        setVideos(videoList);
        setActiveVideoId(videoList.find((v) => v.uploadStatus === "READY")?.id ?? null);
      })
      .catch((err) => {
        if (cancelled) return;
        const msg = apiErrorMessage(err, "Could not load this course");
        setError(msg);
        toast.error(msg);
      })
      .finally(() => !cancelled && setIsLoading(false));

    return () => {
      cancelled = true;
    };
  }, [ready, uuid]);

  const activeVideo = useMemo(
    () => videos.find((v) => v.id === activeVideoId) ?? null,
    [videos, activeVideoId]
  );

  async function reportProgress(videoId: number, watchedSeconds: number) {
    try {
      const enrollment = await videosApi.recordProgress(uuid, videoId, Math.floor(watchedSeconds));
      setProgressPercent(enrollment.progressPercent);
      if (enrollment.completedAt && !wasCompleted.current) {
        wasCompleted.current = true;
        toast.success("🎉 Congratulations! You've completed this course.", { duration: 5000 });
      }
    } catch {
      // A failed progress report shouldn't interrupt playback - fail silently, retry next tick.
    }
  }

  function handleTimeUpdate(e: React.SyntheticEvent<HTMLVideoElement>) {
    const current = e.currentTarget.currentTime;
    if (current - lastReportedSecond.current >= REPORT_INTERVAL_SECONDS && activeVideoId) {
      lastReportedSecond.current = current;
      reportProgress(activeVideoId, current);
    }
  }

  function handleVideoEnd() {
    if (!activeVideoId) return;
    setCompletedVideoIds((prev) => new Set(prev).add(activeVideoId));
    const duration = activeVideo?.durationSeconds ?? 0;
    reportProgress(activeVideoId, duration);

    const currentIndex = videos.findIndex((v) => v.id === activeVideoId);
    const next = videos.slice(currentIndex + 1).find((v) => v.uploadStatus === "READY");
    if (next) setActiveVideoId(next.id);
  }

  function selectVideo(video: CourseVideoResponse) {
    if (video.uploadStatus !== "READY") return;
    lastReportedSecond.current = 0;
    setActiveVideoId(video.id);
  }

  if (!ready || isLoading) {
    return (
      <div className="mx-auto max-w-6xl px-4 py-10 sm:px-6">
        <Skeleton className="mb-6 h-8 w-1/2" />
        <Skeleton className="aspect-video w-full" />
      </div>
    );
  }

  if (error) {
    return (
      <div className="mx-auto flex max-w-lg flex-col items-center gap-3 px-4 py-24 text-center sm:px-6">
        <Lock className="size-8 text-muted-foreground" />
        <p className="font-display text-lg font-semibold">Can&apos;t access this course</p>
        <p className="text-sm text-muted-foreground">{error}</p>
        <button onClick={() => router.push(`/courses/${uuid}`)} className="text-sm font-medium text-primary hover:underline">
          View course page
        </button>
      </div>
    );
  }

  return (
    <div className="mx-auto grid max-w-6xl gap-6 px-4 py-8 sm:px-6 lg:grid-cols-[1fr_340px]">
      <div>
        <h1 className="mb-4 font-display text-xl font-bold">{courseTitle}</h1>
        <div className="aspect-video overflow-hidden rounded-xl bg-black">
          {activeVideo?.playbackUrl ? (
            <video
              key={activeVideo.id}
              src={activeVideo.playbackUrl}
              controls
              autoPlay={false}
              className="h-full w-full"
              onTimeUpdate={handleTimeUpdate}
              onEnded={handleVideoEnd}
            />
          ) : (
            <div className="flex h-full items-center justify-center text-sm text-white/60">
              {videos.length === 0 ? "This course has no lectures yet." : "Select a lecture to get started."}
            </div>
          )}
        </div>
        {activeVideo && (
          <p className="mt-3 font-medium">{activeVideo.title}</p>
        )}
      </div>

      <aside className="flex flex-col gap-4">
        <div className="rounded-xl border border-border bg-card p-4">
          <div className="flex items-center justify-between text-sm">
            <span className="font-medium">Course progress</span>
            <span className="text-muted-foreground">{progressPercent}%</span>
          </div>
          <Progress value={progressPercent} className="mt-2" />
          {progressPercent >= 100 && (
            <p className="mt-3 flex items-center gap-1.5 text-sm font-medium text-success">
              <Award className="size-4" /> Course completed
            </p>
          )}
        </div>

        <div className="overflow-hidden rounded-xl border border-border">
          <p className="border-b border-border bg-muted px-4 py-2.5 text-sm font-semibold">
            Content · {videos.length} lecture{videos.length === 1 ? "" : "s"}
          </p>
          <ul className="max-h-[480px] overflow-y-auto">
            {videos.map((video, idx) => {
              const isActive = video.id === activeVideoId;
              const isReady = video.uploadStatus === "READY";
              const isDone = completedVideoIds.has(video.id);
              return (
                <li key={video.id}>
                  <button
                    disabled={!isReady}
                    onClick={() => selectVideo(video)}
                    className={cn(
                      "flex w-full items-center gap-3 border-b border-border px-4 py-3 text-left text-sm transition-colors last:border-b-0",
                      isActive ? "bg-accent" : "hover:bg-muted",
                      !isReady && "cursor-not-allowed opacity-50"
                    )}
                  >
                    {isDone ? (
                      <CheckCircle2 className="size-4 shrink-0 text-success" />
                    ) : isReady ? (
                      <Circle className="size-4 shrink-0 text-muted-foreground" />
                    ) : (
                      <Loader2 className="size-4 shrink-0 animate-spin text-muted-foreground" />
                    )}
                    <span className="flex-1">
                      {idx + 1}. {video.title}
                    </span>
                    <span className="font-mono text-xs text-muted-foreground">
                      {formatDuration(video.durationSeconds)}
                    </span>
                  </button>
                </li>
              );
            })}
          </ul>
        </div>
      </aside>
    </div>
  );
}
