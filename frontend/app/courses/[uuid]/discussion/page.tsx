"use client";

import { useEffect, useState, use as usePromise } from "react";
import Link from "next/link";
import toast from "react-hot-toast";
import { ArrowLeft } from "lucide-react";
import { coursesApi } from "@/lib/api/courses";
import { apiErrorMessage } from "@/lib/axiosClient";
import { useRequireRole } from "@/hooks/useRequireRole";
import { Skeleton } from "@/components/ui/skeleton";
import { DiscussionPanel } from "@/components/DiscussionPanel";
import type { CourseDetailResponse } from "@/lib/types";

export default function CourseDiscussionPage({ params }: { params: Promise<{ uuid: string }> }) {
  const { uuid } = usePromise(params);
  // Any logged-in role can join the discussion (see CoursePostController) - only the moderation
  // permission (canModerate) is restricted below, there's no restriction at the page level.
  const { ready, user } = useRequireRole();

  const [course, setCourse] = useState<CourseDetailResponse | null>(null);

  useEffect(() => {
    if (!ready) return;
    coursesApi
      .detail(uuid)
      .then(setCourse)
      .catch((err) => toast.error(apiErrorMessage(err, "Could not load this course")));
  }, [ready, uuid]);

  if (!ready || !course) {
    return (
      <div className="mx-auto max-w-3xl px-4 py-10 sm:px-6">
        <Skeleton className="mb-6 h-8 w-1/2" />
        <Skeleton className="h-40 w-full" />
      </div>
    );
  }

  const canModerate = user?.role === "ADMIN" || user?.uuid === course.instructorUuid;
  const backHref = user?.role === "INSTRUCTOR" ? `/instructor/courses/${uuid}` : `/learn/${uuid}`;

  return (
    <div className="mx-auto max-w-3xl px-4 py-10 sm:px-6">
      <Link href={backHref} className="mb-6 inline-flex items-center gap-1.5 text-sm text-muted-foreground hover:text-foreground">
        <ArrowLeft className="size-4" /> Back to course
      </Link>
      <h1 className="mb-1 font-display text-xl font-bold">Discussion</h1>
      <p className="mb-6 text-sm text-muted-foreground">{course.title}</p>

      <DiscussionPanel courseUuid={uuid} canModerate={canModerate} />
    </div>
  );
}
