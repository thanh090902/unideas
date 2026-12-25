"use client";

import { useEffect, useMemo, useRef, useState, use as usePromise } from "react";
import { useRouter } from "next/navigation";
import axios from "axios";
import toast from "react-hot-toast";
import Link from "next/link";
import { CheckCircle2, Circle, Lock, Loader2, Award, HelpCircle, FileCheck2, MessagesSquare } from "lucide-react";
import { coursesApi } from "@/lib/api/courses";
import { videosApi } from "@/lib/api/videos";
import { quizApi } from "@/lib/api/quiz";
import { enrollmentsApi } from "@/lib/api/enrollments";
import { apiErrorMessage } from "@/lib/axiosClient";
import { useRequireRole } from "@/hooks/useRequireRole";
import { Progress } from "@/components/ui/progress";
import { Skeleton } from "@/components/ui/skeleton";
import { Button } from "@/components/ui/button";
import { QuizPanel } from "@/components/QuizPanel";
import { VideoPlayer } from "@/components/VideoPlayer";
import { RateCourseForm } from "@/components/course/RateCourseForm";
import { cn, formatDuration } from "@/lib/utils";
import type { CourseVideoResponse, QuizResponse } from "@/lib/types";

// How many seconds must pass between progress reports to the server -
// avoids flooding the API (timeupdate fires ~4x/sec).
const REPORT_INTERVAL_SECONDS = 8;

export default function LearnPage({ params }: { params: Promise<{ uuid: string }> }) {
  const { uuid } = usePromise(params);
  const { ready } = useRequireRole(["STUDENT"]);
  const router = useRouter();

  const [courseTitle, setCourseTitle] = useState("");
  // false = the instructor disabled "must watch fully" for this course - anti-skip is entirely bypassed in the player.
  const [strictProgressEnabled, setStrictProgressEnabled] = useState(true);
  const [videos, setVideos] = useState<CourseVideoResponse[]>([]);
  const [activeVideoId, setActiveVideoId] = useState<number | null>(null);
  const [progressPercent, setProgressPercent] = useState(0);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  // List of videos that just finished WITHIN THIS SESSION - only for an immediate response before the refetch completes.
  // The real "completed" state is always read from video.completed (server), see the isDone computation below.
  const [justFinishedIds, setJustFinishedIds] = useState<Set<number>>(new Set());
  const [quiz, setQuiz] = useState<QuizResponse | null>(null);
  const [quizState, setQuizState] = useState<"hidden" | "loading" | "required" | "shown" | "none">("hidden");
  const [isCourseCompleted, setIsCourseCompleted] = useState(false);

  const lastReportedSecond = useRef(0);
  const wasCompleted = useRef(false);

  useEffect(() => {
    if (!ready) return;
    let cancelled = false;

    Promise.all([coursesApi.detail(uuid), videosApi.list(uuid), enrollmentsApi.mine()])
      .then(([course, videoList, enrollments]) => {
        if (cancelled) return;
        setCourseTitle(course.title);
        setStrictProgressEnabled(course.strictProgressEnabled);
        setVideos(videoList);
        setActiveVideoId(videoList.find((v) => v.uploadStatus === "READY" && !v.locked)?.id ?? null);

        // Reload the progress already saved on the server - without this step, the progress bar would
        // always show 0% after every page reload even though the data was actually saved (this is the exact bug that occurred).
        const myEnrollment = enrollments.find((e) => e.courseUuid === uuid);
        if (myEnrollment) {
          setProgressPercent(myEnrollment.progressPercent);
          wasCompleted.current = !!myEnrollment.completedAt;
          setIsCourseCompleted(!!myEnrollment.completedAt);
        }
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

  // Every time the video being watched changes, automatically check whether this video has a quiz - to
  // warn the student up front that this is a required step before they finish and get blocked from moving to the next video.
  useEffect(() => {
    setQuiz(null);

    if (!activeVideoId) {
      setQuizState("hidden");
      return;
    }

    let cancelled = false;
    setQuizState("loading");
    quizApi
      .get(uuid, activeVideoId)
      .then((q) => {
        if (cancelled) return;
        setQuiz(q);
        setQuizState("required");
      })
      .catch((err) => {
        if (cancelled) return;
        setQuizState(axios.isAxiosError(err) && err.response?.status === 404 ? "none" : "hidden");
      });

    return () => {
      cancelled = true;
    };
  }, [activeVideoId, uuid]);

  async function reportProgress(videoId: number, watchedSeconds: number) {
    try {
      const enrollment = await videosApi.recordProgress(uuid, videoId, Math.floor(watchedSeconds));
      setProgressPercent(enrollment.progressPercent);
      if (enrollment.completedAt && !wasCompleted.current) {
        wasCompleted.current = true;
        setIsCourseCompleted(true);
        toast.success("🎉 Congratulations! You've completed this course.", { duration: 5000 });
      }
    } catch {
      // A failed progress report shouldn't interrupt playback - fail silently, retry next tick.
    }
  }

  function handleProgress(currentTime: number) {
    if (!activeVideoId) return;
    if (currentTime - lastReportedSecond.current >= REPORT_INTERVAL_SECONDS) {
      lastReportedSecond.current = currentTime;
      reportProgress(activeVideoId, currentTime);
    }
  }

  async function handleVideoEnd() {
    if (!activeVideoId) return;
    const finishedId = activeVideoId;
    setJustFinishedIds((prev) => new Set(prev).add(finishedId));
    const duration = activeVideo?.durationSeconds ?? 0;

    // Both of these steps must finish before reading "videos" again - otherwise activeVideo.completed would
    // still be stale data (from the previous page load) and the quiz Submit button would report it locked even though
    // the video was really just finished (this is exactly the bug: had to reload the page before Submit worked).
    await reportProgress(finishedId, duration);
    const freshVideos = await refreshVideos();

    const currentIndex = freshVideos.findIndex((v) => v.id === finishedId);
    const next = freshVideos.slice(currentIndex + 1).find((v) => v.uploadStatus === "READY" && !v.locked);
    if (next) selectVideo(next);
  }

  function selectVideo(video: CourseVideoResponse) {
    if (video.uploadStatus !== "READY") return;
    if (video.locked) {
      toast("Complete the quiz for an earlier lecture to unlock this one.", { icon: "🔒" });
      return;
    }
    lastReportedSecond.current = 0;
    setActiveVideoId(video.id);
  }

  // Called again after submitting a quiz or when a video just ended - re-fetches the correct completed/
  // locked/firstPassCompleted state from the server. Returns the freshly fetched list so the caller
  // isn't stuck with a "stale closure" over the "videos" state (setState doesn't update immediately).
  async function refreshVideos(): Promise<CourseVideoResponse[]> {
    try {
      const videoList = await videosApi.list(uuid);
      setVideos(videoList);
      return videoList;
    } catch {
      // The old list is still usable - don't block the UI over one failed refresh.
      return videos;
    }
  }

  function handleTakeQuiz() {
    if (quiz) setQuizState("shown");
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
        <div className="mb-4 flex items-center justify-between gap-3">
          <h1 className="font-display text-xl font-bold">{courseTitle}</h1>
          <div className="flex shrink-0 items-center gap-2">
            <Link
              href={`/courses/${uuid}/discussion`}
              className="flex items-center gap-1.5 rounded-lg border border-border px-3 py-1.5 text-sm font-medium hover:bg-muted"
            >
              <MessagesSquare className="size-4" /> Discussion
            </Link>
            <Link
              href={`/learn/${uuid}/exams`}
              className="flex items-center gap-1.5 rounded-lg border border-border px-3 py-1.5 text-sm font-medium hover:bg-muted"
            >
              <FileCheck2 className="size-4" /> Exams
            </Link>
          </div>
        </div>
        <div className="aspect-video overflow-hidden rounded-xl bg-black">
          {activeVideo?.playbackUrl ? (
            <VideoPlayer
              key={activeVideo.id}
              src={activeVideo.playbackUrl}
              initialWatchedSeconds={activeVideo.watchedSeconds ?? 0}
              initialFirstPassCompleted={!strictProgressEnabled || !!activeVideo.firstPassCompleted}
              onProgress={handleProgress}
              onEnded={handleVideoEnd}
            />
          ) : (
            <div className="flex h-full items-center justify-center text-sm text-white/60">
              {videos.length === 0 ? "This course has no lectures yet." : "Select a lecture to get started."}
            </div>
          )}
        </div>
        {activeVideo && <p className="mt-3 font-medium">{activeVideo.title}</p>}

        {activeVideo && quizState === "required" && (
          <div className="mt-4 flex items-center justify-between gap-3 rounded-lg border border-primary/40 bg-accent px-4 py-3">
            <div className="flex items-center gap-2 text-sm">
              <HelpCircle className="size-4 shrink-0 text-primary" />
              <span>
                This lecture has a quiz.{" "}
                {!strictProgressEnabled || activeVideo.completed
                  ? "You can submit it now."
                  : "You can preview it now, but finish the lecture to submit and unlock the next one."}
              </span>
            </div>
            <Button type="button" size="sm" onClick={handleTakeQuiz}>
              {!strictProgressEnabled || activeVideo.completed ? "Take the quiz" : "Preview the quiz"}
            </Button>
          </div>
        )}

        {activeVideo && quizState === "shown" && quiz && (
          <div className="mt-4">
            <QuizPanel
              quiz={quiz}
              canSubmit={!strictProgressEnabled || !!activeVideo.completed}
              onClose={() => setQuizState("required")}
              onSubmitted={refreshVideos}
            />
          </div>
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

        {isCourseCompleted && <RateCourseForm courseUuid={uuid} />}

        <div className="overflow-hidden rounded-xl border border-border">
          <p className="border-b border-border bg-muted px-4 py-2.5 text-sm font-semibold">
            Content · {videos.length} lecture{videos.length === 1 ? "" : "s"}
          </p>
          <ul className="max-h-[480px] overflow-y-auto">
            {videos.map((video, idx) => {
              const isActive = video.id === activeVideoId;
              const isReady = video.uploadStatus === "READY";
              // Prioritize server data (video.completed) - justFinishedIds is only used for an immediate
              // response right when a video just ends, before the next refetch confirms it.
              const isDone = !!video.completed || justFinishedIds.has(video.id);
              const isLocked = !!video.locked;
              return (
                <li key={video.id}>
                  <button
                    disabled={!isReady}
                    onClick={() => selectVideo(video)}
                    className={cn(
                      "flex w-full items-center gap-3 border-b border-border px-4 py-3 text-left text-sm transition-colors last:border-b-0",
                      isActive ? "bg-accent" : "hover:bg-muted",
                      (!isReady || isLocked) && "cursor-not-allowed opacity-50"
                    )}
                  >
                    {isLocked ? (
                      <Lock className="size-4 shrink-0 text-muted-foreground" />
                    ) : isDone ? (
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
