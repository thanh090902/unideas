"use client";

import { useRef, useState } from "react";
import { ThumbsUp } from "lucide-react";
import { reactionApi } from "@/lib/api/discussion";
import { useClickOutside } from "@/hooks/useClickOutside";
import type { ReactionSummaryResponse, ReactionType } from "@/lib/types";
import { cn } from "@/lib/utils";

const REACTIONS: { type: ReactionType; emoji: string; label: string }[] = [
  { type: "LIKE", emoji: "👍", label: "Like" },
  { type: "LOVE", emoji: "❤️", label: "Love" },
  { type: "HAHA", emoji: "😆", label: "Haha" },
  { type: "WOW", emoji: "😮", label: "Wow" },
  { type: "SAD", emoji: "😢", label: "Sad" },
  { type: "ANGRY", emoji: "😠", label: "Angry" },
];

function emojiFor(type: ReactionType) {
  return REACTIONS.find((r) => r.type === type)?.emoji ?? "👍";
}

// Recompute the summary right on the client (optimistic) before waiting for the server's response, so a reaction
// feels instant like Facebook - the real request only confirms it, or rolls it back on error.
function applyOptimistic(
  summary: ReactionSummaryResponse,
  nextReaction: ReactionType | null
): ReactionSummaryResponse {
  const countsByType = { ...summary.countsByType };
  let totalCount = summary.totalCount;

  if (summary.myReaction) {
    countsByType[summary.myReaction] = Math.max(0, (countsByType[summary.myReaction] ?? 1) - 1);
    totalCount -= 1;
  }
  if (nextReaction) {
    countsByType[nextReaction] = (countsByType[nextReaction] ?? 0) + 1;
    totalCount += 1;
  }

  return { totalCount, countsByType, myReaction: nextReaction };
}

type Target = { kind: "post"; uuid: string } | { kind: "comment"; uuid: string };

export function ReactionBar({
  target,
  summary,
  onChange,
}: {
  target: Target;
  summary: ReactionSummaryResponse;
  onChange: (summary: ReactionSummaryResponse) => void;
}) {
  const [showPicker, setShowPicker] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const ref = useRef<HTMLDivElement>(null);
  useClickOutside(ref, () => setShowPicker(false));

  const breakdownTitle = REACTIONS.map((r) => [r.emoji, summary.countsByType[r.type] ?? 0] as const)
    .filter(([, count]) => count > 0)
    .map(([emoji, count]) => `${emoji} ${count}`)
    .join("  ");

  async function pick(type: ReactionType) {
    if (isSubmitting) return;
    setShowPicker(false);
    const previous = summary;
    const removingReaction = summary.myReaction === type;
    onChange(applyOptimistic(summary, removingReaction ? null : type));
    setIsSubmitting(true);
    try {
      if (removingReaction) {
        if (target.kind === "post") await reactionApi.unreactToPost(target.uuid);
        else await reactionApi.unreactToComment(target.uuid);
      } else {
        const updated =
          target.kind === "post"
            ? await reactionApi.reactToPost(target.uuid, type)
            : await reactionApi.reactToComment(target.uuid, type);
        onChange(updated);
      }
    } catch {
      onChange(previous);
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <div className="relative inline-flex items-center" ref={ref}>
      {showPicker && (
        <div className="absolute bottom-full left-0 z-10 mb-1 flex items-center gap-0.5 rounded-full border border-border bg-card px-1.5 py-1 shadow-md">
          {REACTIONS.map((r) => (
            <button
              key={r.type}
              type="button"
              title={r.label}
              onClick={() => pick(r.type)}
              className="rounded-full p-1 text-base transition-transform hover:scale-125"
            >
              {r.emoji}
            </button>
          ))}
        </div>
      )}

      <button
        type="button"
        disabled={isSubmitting}
        title={breakdownTitle || undefined}
        onClick={() => setShowPicker((v) => !v)}
        className={cn(
          "flex items-center gap-1 rounded-full px-2 py-0.5 text-xs font-medium",
          summary.myReaction ? "bg-primary/15 text-primary" : "text-muted-foreground hover:bg-muted"
        )}
      >
        <span>
          {summary.myReaction ? emojiFor(summary.myReaction) : <ThumbsUp className="size-3.5" />}
        </span>
        <span>{summary.myReaction ? REACTIONS.find((r) => r.type === summary.myReaction)?.label : "Like"}</span>
        {summary.totalCount > 0 && <span className="text-muted-foreground">· {summary.totalCount}</span>}
      </button>
    </div>
  );
}
