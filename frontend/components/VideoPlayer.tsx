"use client";

import { useEffect, useRef, useState } from "react";
import toast from "react-hot-toast";
import { Lock, Maximize, Pause, Play, Volume2, VolumeX } from "lucide-react";
import { cn, formatDuration } from "@/lib/utils";

// Custom player replacing the browser's default <video controls>: the native controls CANNOT be
// reliably blocked from seeking via JS (clicking directly on the browser's own scrubber bar can
// bypass the blocking logic on the "seeking" event in some browsers/interactions) - we have to build our
// own progress bar to fully control pointer/keyboard. This is the UX layer; the backend (recordProgress) is
// still the real enforcement layer, capping based on actual elapsed real time (see CourseVideoServiceImpl).
//
// Initial user feedback said this was too strict: loosened in 3 directions (keeping the backend's
// real strictness, just softening the experience):
// 1. Allow raising playback speed 0.5x-2x even while locked - watching fast is still watching fully,
//    not skipping. The backend already tolerates up to 2x speed (PLAYBACK_ALLOWANCE_MULTIPLIER), so this
//    is completely safe, no backend change needed.
// 2. Reduce "nagging": only show one toast the first time per video (doesn't repeat over time), relying
//    mainly on a visual cue instead (not-allowed cursor + a different color on the progress bar).
// 3. Relax the tolerance for dragging near the edge from 1s to 4s - avoid the feeling of being blocked over a stray few pixels.
const SEEK_TOLERANCE_SECONDS = 4;
const FIRST_PASS_THRESHOLD = 0.98;
const ARROW_SEEK_SECONDS = 5;
const PLAYBACK_RATES = [0.5, 1, 1.25, 1.5, 2] as const;

export function VideoPlayer({
  src,
  initialWatchedSeconds,
  initialFirstPassCompleted,
  onProgress,
  onEnded,
}: {
  src: string;
  initialWatchedSeconds: number;
  initialFirstPassCompleted: boolean;
  onProgress: (currentTime: number) => void;
  onEnded: () => void;
}) {
  const videoRef = useRef<HTMLVideoElement>(null);
  const trackRef = useRef<HTMLDivElement>(null);
  const maxWatchedRef = useRef(initialWatchedSeconds);
  const unlockedRef = useRef(initialFirstPassCompleted);
  const hasWarnedRef = useRef(false);

  const [isPlaying, setIsPlaying] = useState(false);
  const [isMuted, setIsMuted] = useState(false);
  const [currentTime, setCurrentTime] = useState(0);
  const [duration, setDuration] = useState(0);
  const [isUnlocked, setIsUnlocked] = useState(initialFirstPassCompleted);
  const [isDragging, setIsDragging] = useState(false);
  const [isHoveringLocked, setIsHoveringLocked] = useState(false);
  const [playbackRate, setPlaybackRate] = useState(1);
  const [showSpeedMenu, setShowSpeedMenu] = useState(false);

  // New video (switched lecture) - reload the anti-seek watermark from the progress already saved on the server for that video.
  // ONLY depends on "src": initialWatchedSeconds/initialFirstPassCompleted are just "seed" values read
  // once when this video starts - if added to the dependency array, every time the parent component refetches
  // data (e.g. after submitting a quiz, or after a video ends) while the video being watched has NOT changed, this
  // effect would still re-run and wrongly reset currentTime/isPlaying mid-playback, causing a visual glitch.
  useEffect(() => {
    maxWatchedRef.current = initialWatchedSeconds;
    unlockedRef.current = initialFirstPassCompleted;
    hasWarnedRef.current = false;
    setIsUnlocked(initialFirstPassCompleted);
    setCurrentTime(0);
    setIsPlaying(false);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [src]);

  // Playback speed stays the same when switching videos, not reset to 1x every time - once a student
  // picks a speed they're used to, keep it for the whole course.
  useEffect(() => {
    if (videoRef.current) videoRef.current.playbackRate = playbackRate;
  }, [playbackRate, src]);

  function markUnlocked() {
    if (unlockedRef.current) return;
    unlockedRef.current = true;
    setIsUnlocked(true);
  }

  function warnBlockedSeek() {
    if (hasWarnedRef.current) return;
    hasWarnedRef.current = true;
    toast("Watch to this point first — skipping ahead is disabled until you finish once.", { icon: "🔒" });
  }

  function togglePlay() {
    const v = videoRef.current;
    if (!v) return;
    if (v.paused) v.play().catch(() => {});
    else v.pause();
  }

  function clampAndSeek(targetSeconds: number) {
    const v = videoRef.current;
    if (!v || !duration) return;
    let target = Math.min(Math.max(targetSeconds, 0), duration);

    if (!unlockedRef.current && target > maxWatchedRef.current + SEEK_TOLERANCE_SECONDS) {
      target = maxWatchedRef.current;
      warnBlockedSeek();
    }

    v.currentTime = target;
    setCurrentTime(target);
  }

  function seekToClientX(clientX: number) {
    const track = trackRef.current;
    if (!track || !duration) return;
    const rect = track.getBoundingClientRect();
    const ratio = Math.min(1, Math.max(0, (clientX - rect.left) / rect.width));
    clampAndSeek(ratio * duration);
  }

  function handleTrackPointerDown(e: React.PointerEvent<HTMLDivElement>) {
    setIsDragging(true);
    e.currentTarget.setPointerCapture(e.pointerId);
    seekToClientX(e.clientX);
  }

  function handleTrackPointerMove(e: React.PointerEvent<HTMLDivElement>) {
    if (isDragging) {
      seekToClientX(e.clientX);
      return;
    }

    // Not dragging, just hovering - switch the cursor to "not-allowed" when over a locked region,
    // reducing reliance on the toast (item 2: less "nagging", relying on a visual cue).
    if (!unlockedRef.current && trackRef.current && duration) {
      const rect = trackRef.current.getBoundingClientRect();
      const ratio = Math.min(1, Math.max(0, (e.clientX - rect.left) / rect.width));
      setIsHoveringLocked(ratio * duration > maxWatchedRef.current + SEEK_TOLERANCE_SECONDS);
    }
  }

  function handleTrackPointerLeave() {
    setIsHoveringLocked(false);
  }

  function handleTrackPointerUp(e: React.PointerEvent<HTMLDivElement>) {
    setIsDragging(false);
    e.currentTarget.releasePointerCapture(e.pointerId);
  }

  function handleTimeUpdate(e: React.SyntheticEvent<HTMLVideoElement>) {
    const current = e.currentTarget.currentTime;
    setCurrentTime(current);

    if (current > maxWatchedRef.current) maxWatchedRef.current = current;
    if (!unlockedRef.current && duration && current >= duration * FIRST_PASS_THRESHOLD) {
      markUnlocked();
    }

    onProgress(current);
  }

  function handleEnded() {
    markUnlocked();
    onEnded();
  }

  function handleKeyDown(e: React.KeyboardEvent<HTMLDivElement>) {
    const v = videoRef.current;
    if (!v) return;

    if (e.key === " " || e.key === "k") {
      e.preventDefault();
      togglePlay();
    } else if (e.key === "ArrowRight") {
      e.preventDefault();
      clampAndSeek(v.currentTime + ARROW_SEEK_SECONDS);
    } else if (e.key === "ArrowLeft") {
      e.preventDefault();
      clampAndSeek(v.currentTime - ARROW_SEEK_SECONDS);
    }
  }

  function toggleMute() {
    const v = videoRef.current;
    if (!v) return;
    v.muted = !v.muted;
    setIsMuted(v.muted);
  }

  function toggleFullscreen() {
    const container = trackRef.current?.closest("[data-video-container]");
    if (container) (container as HTMLElement).requestFullscreen?.().catch(() => {});
  }

  const watchedLimitPercent = duration ? (Math.min(isUnlocked ? duration : maxWatchedRef.current, duration) / duration) * 100 : 0;
  const playedPercent = duration ? (currentTime / duration) * 100 : 0;

  return (
    <div
      data-video-container
      className="group relative h-full w-full outline-none"
      tabIndex={0}
      onKeyDown={handleKeyDown}
    >
      <video
        ref={videoRef}
        key={src}
        src={src}
        className="h-full w-full"
        onClick={togglePlay}
        onPlay={() => setIsPlaying(true)}
        onPause={() => setIsPlaying(false)}
        onLoadedMetadata={(e) => setDuration(e.currentTarget.duration)}
        onTimeUpdate={handleTimeUpdate}
        onEnded={handleEnded}
      />

      {!isPlaying && (
        <button
          type="button"
          onClick={togglePlay}
          aria-label="Play"
          className="absolute inset-0 flex items-center justify-center bg-black/20 transition-opacity"
        >
          <span className="flex size-14 items-center justify-center rounded-full bg-white/90 text-black">
            <Play className="size-6 translate-x-0.5" />
          </span>
        </button>
      )}

      <div className="absolute inset-x-0 bottom-0 flex flex-col gap-1.5 bg-gradient-to-t from-black/85 to-transparent p-3 pt-10 opacity-0 transition-opacity group-hover:opacity-100 group-focus-within:opacity-100">
        <div
          ref={trackRef}
          className={cn("relative flex h-3 w-full items-center", isHoveringLocked ? "cursor-not-allowed" : "cursor-pointer")}
          onPointerDown={handleTrackPointerDown}
          onPointerMove={handleTrackPointerMove}
          onPointerUp={handleTrackPointerUp}
          onPointerLeave={handleTrackPointerLeave}
        >
          <div className="relative h-1.5 w-full overflow-hidden rounded-full bg-white/25">
            {!isUnlocked && (
              <div className="absolute inset-y-0 left-0 bg-white/30" style={{ width: `${watchedLimitPercent}%` }} />
            )}
            <div className="absolute inset-y-0 left-0 rounded-full bg-primary" style={{ width: `${playedPercent}%` }} />
          </div>
          <div
            className="absolute top-1/2 size-3 -translate-y-1/2 -translate-x-1/2 rounded-full bg-primary shadow"
            style={{ left: `${playedPercent}%` }}
          />
        </div>

        <div className="flex items-center gap-3 text-white">
          <button type="button" onClick={togglePlay} aria-label={isPlaying ? "Pause" : "Play"} className="rounded p-1 hover:bg-white/10">
            {isPlaying ? <Pause className="size-4" /> : <Play className="size-4" />}
          </button>
          <button type="button" onClick={toggleMute} aria-label={isMuted ? "Unmute" : "Mute"} className="rounded p-1 hover:bg-white/10">
            {isMuted ? <VolumeX className="size-4" /> : <Volume2 className="size-4" />}
          </button>
          <span className="font-mono text-xs">
            {formatDuration(Math.floor(currentTime))} / {formatDuration(Math.floor(duration))}
          </span>
          {!isUnlocked && (
            <span className={cn("flex items-center gap-1 text-xs text-white/70")}>
              <Lock className="size-3" /> Finish once to unlock seeking
            </span>
          )}

          <div className="relative ml-auto">
            <button
              type="button"
              onClick={() => setShowSpeedMenu((v) => !v)}
              className="rounded px-1.5 py-1 font-mono text-xs hover:bg-white/10"
              aria-label="Playback speed"
            >
              {playbackRate}x
            </button>
            {showSpeedMenu && (
              <div className="absolute bottom-full right-0 mb-1 flex flex-col rounded-md bg-black/90 py-1 shadow-lg">
                {PLAYBACK_RATES.map((rate) => (
                  <button
                    key={rate}
                    type="button"
                    onClick={() => {
                      setPlaybackRate(rate);
                      setShowSpeedMenu(false);
                    }}
                    className={cn(
                      "px-4 py-1 text-left font-mono text-xs hover:bg-white/10",
                      rate === playbackRate && "text-primary"
                    )}
                  >
                    {rate}x
                  </button>
                ))}
              </div>
            )}
          </div>

          <button type="button" onClick={toggleFullscreen} aria-label="Fullscreen" className="rounded p-1 hover:bg-white/10">
            <Maximize className="size-4" />
          </button>
        </div>
      </div>
    </div>
  );
}
