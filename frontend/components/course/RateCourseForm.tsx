"use client";

import { useEffect, useState } from "react";
import toast from "react-hot-toast";
import { Award } from "lucide-react";
import { ratingsApi } from "@/lib/api/ratings";
import { apiErrorMessage } from "@/lib/axiosClient";
import { Button } from "@/components/ui/button";
import { Textarea } from "@/components/ui/textarea";
import { StarPicker } from "@/components/course/RatingStars";

// Shown in the /learn/[uuid] page sidebar when enrollment.completedAt != null (see app/learn/[uuid]/page.tsx).
// An upsert - if already rated, reload the old star/comment to edit, not "can only submit once".
export function RateCourseForm({ courseUuid }: { courseUuid: string }) {
  const [rating, setRating] = useState(0);
  const [comment, setComment] = useState("");
  const [isLoaded, setIsLoaded] = useState(false);
  const [isSaving, setIsSaving] = useState(false);
  const [hasRated, setHasRated] = useState(false);

  useEffect(() => {
    let cancelled = false;
    ratingsApi
      .mine(courseUuid)
      .then((existing) => {
        if (cancelled || !existing) return;
        setRating(existing.rating);
        setComment(existing.comment ?? "");
        setHasRated(true);
      })
      .finally(() => !cancelled && setIsLoaded(true));
    return () => {
      cancelled = true;
    };
  }, [courseUuid]);

  async function handleSave() {
    if (rating < 1) {
      toast.error("Pick a star rating first");
      return;
    }
    setIsSaving(true);
    try {
      await ratingsApi.upsert(courseUuid, { rating, comment: comment.trim() || undefined });
      setHasRated(true);
      toast.success(hasRated ? "Rating updated" : "Thanks for rating this course!");
    } catch (err) {
      toast.error(apiErrorMessage(err, "Could not save your rating"));
    } finally {
      setIsSaving(false);
    }
  }

  if (!isLoaded) return null;

  return (
    <div className="rounded-xl border border-border bg-card p-4">
      <div className="mb-3 flex items-center gap-1.5 text-sm font-medium">
        <Award className="size-4 text-primary" />
        {hasRated ? "Your rating" : "Rate this course"}
      </div>
      <StarPicker value={rating} onChange={setRating} />
      <Textarea
        className="mt-3 min-h-20"
        placeholder="Share what you thought of this course (optional)"
        value={comment}
        onChange={(e) => setComment(e.target.value)}
        maxLength={2000}
      />
      <Button size="sm" className="mt-3 w-full" disabled={isSaving} onClick={handleSave}>
        {isSaving ? "Saving..." : hasRated ? "Update rating" : "Submit rating"}
      </Button>
    </div>
  );
}
