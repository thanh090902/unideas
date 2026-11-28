"use client";

import { useEffect, useState } from "react";
import { MessageSquare } from "lucide-react";
import { ratingsApi } from "@/lib/api/ratings";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { EmptyState } from "@/components/EmptyState";
import { Dialog, DialogContent, DialogHeader, DialogTitle, DialogDescription } from "@/components/ui/dialog";
import { RatingStars } from "@/components/course/RatingStars";
import { formatDate } from "@/lib/utils";
import type { RatingResponse } from "@/lib/types";

export function CourseReviewsDialog({
  courseUuid,
  open,
  onOpenChange,
  ratingCount,
}: {
  courseUuid: string;
  open: boolean;
  onOpenChange: (open: boolean) => void;
  ratingCount: number;
}) {
  const [reviews, setReviews] = useState<RatingResponse[]>([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [isLoading, setIsLoading] = useState(true);

  useEffect(() => {
    if (!open) return;
    setIsLoading(true);
    ratingsApi
      .list(courseUuid, page, 10)
      .then((res) => {
        setReviews(res.content);
        setTotalPages(res.totalPages);
      })
      .finally(() => setIsLoading(false));
  }, [open, courseUuid, page]);

  useEffect(() => {
    if (open) setPage(0);
  }, [open]);

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-lg">
        <DialogHeader>
          <DialogTitle>Student reviews</DialogTitle>
          <DialogDescription>
            {ratingCount} rating{ratingCount === 1 ? "" : "s"} from students who completed this course.
          </DialogDescription>
        </DialogHeader>

        <div className="flex max-h-[55vh] flex-col gap-4 overflow-y-auto">
          {isLoading ? (
            <>
              <Skeleton className="h-16 w-full" />
              <Skeleton className="h-16 w-full" />
            </>
          ) : reviews.length === 0 ? (
            <EmptyState icon={MessageSquare} title="No reviews yet" />
          ) : (
            reviews.map((r) => (
              <div key={r.uuid} className="rounded-lg border border-border p-3.5">
                <div className="flex items-center justify-between gap-2">
                  <p className="text-sm font-medium">{r.studentName}</p>
                  <span className="text-xs text-muted-foreground">{formatDate(r.createdAt)}</span>
                </div>
                <RatingStars value={r.rating} className="mt-1" />
                {r.comment && <p className="mt-2 text-sm text-foreground/90">{r.comment}</p>}
              </div>
            ))
          )}
        </div>

        {totalPages > 1 && (
          <div className="mt-2 flex items-center justify-center gap-3">
            <Button variant="outline" size="sm" disabled={page === 0} onClick={() => setPage((p) => p - 1)}>
              Previous
            </Button>
            <span className="text-sm text-muted-foreground">
              Page {page + 1} of {totalPages}
            </span>
            <Button variant="outline" size="sm" disabled={page >= totalPages - 1} onClick={() => setPage((p) => p + 1)}>
              Next
            </Button>
          </div>
        )}
      </DialogContent>
    </Dialog>
  );
}
