"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { GraduationCap, PlayCircle, Award } from "lucide-react";
import { enrollmentsApi } from "@/lib/api/enrollments";
import { useRequireRole } from "@/hooks/useRequireRole";
import { Card, CardContent } from "@/components/ui/card";
import { Button } from "@/components/ui/button";
import { Progress } from "@/components/ui/progress";
import { Skeleton } from "@/components/ui/skeleton";
import { EmptyState } from "@/components/EmptyState";
import { formatDate } from "@/lib/utils";
import type { EnrollmentResponse } from "@/lib/types";

export default function MyLearningPage() {
  const { ready } = useRequireRole(["STUDENT"]);
  const [enrollments, setEnrollments] = useState<EnrollmentResponse[]>([]);
  const [isLoading, setIsLoading] = useState(true);

  useEffect(() => {
    if (!ready) return;
    enrollmentsApi
      .mine()
      .then(setEnrollments)
      .finally(() => setIsLoading(false));
  }, [ready]);

  if (!ready) return null;

  return (
    <div className="mx-auto max-w-4xl px-4 py-10 sm:px-6">
      <h1 className="font-display text-2xl font-bold">Học tập của tôi</h1>

      {isLoading ? (
        <div className="mt-6 flex flex-col gap-3">
          <Skeleton className="h-24 w-full" />
          <Skeleton className="h-24 w-full" />
        </div>
      ) : enrollments.length === 0 ? (
        <div className="mt-6">
          <EmptyState
            icon={GraduationCap}
            title="Bạn chưa ghi danh khoá học nào"
            description="Khám phá thư viện khoá học để bắt đầu học tập."
            action={
              <Link href="/">
                <Button variant="outline">Khám phá khoá học</Button>
              </Link>
            }
          />
        </div>
      ) : (
        <div className="mt-6 flex flex-col gap-4">
          {enrollments.map((e) => (
            <Card key={e.courseUuid}>
              <CardContent className="flex flex-col gap-3 p-5 sm:flex-row sm:items-center sm:justify-between">
                <div className="flex-1">
                  <div className="flex items-center gap-2">
                    <p className="font-display font-semibold">{e.courseTitle}</p>
                    {e.completedAt && (
                      <span className="flex items-center gap-1 text-xs font-medium text-success">
                        <Award className="size-3.5" /> Đã hoàn thành
                      </span>
                    )}
                  </div>
                  <p className="mt-1 text-xs text-muted-foreground">Ghi danh ngày {formatDate(e.enrolledAt)}</p>
                  <div className="mt-3 flex items-center gap-3">
                    <Progress value={e.progressPercent} className="max-w-48" />
                    <span className="text-xs font-medium text-muted-foreground">{e.progressPercent}%</span>
                  </div>
                </div>
                <Link href={`/learn/${e.courseUuid}`}>
                  <Button>
                    <PlayCircle className="size-4" /> Tiếp tục học
                  </Button>
                </Link>
              </CardContent>
            </Card>
          ))}
        </div>
      )}
    </div>
  );
}
