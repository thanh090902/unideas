"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { Plus, BookOpen, Pencil } from "lucide-react";
import { coursesApi } from "@/lib/api/courses";
import { useRequireRole } from "@/hooks/useRequireRole";
import { CourseStatusBadge } from "@/components/StatusBadge";
import { Card, CardContent } from "@/components/ui/card";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { EmptyState } from "@/components/EmptyState";
import { formatMoney } from "@/lib/utils";
import type { CourseSummaryResponse } from "@/lib/types";

export default function InstructorDashboardPage() {
  const { ready } = useRequireRole(["INSTRUCTOR"]);
  const [courses, setCourses] = useState<CourseSummaryResponse[]>([]);
  const [isLoading, setIsLoading] = useState(true);

  useEffect(() => {
    if (!ready) return;
    coursesApi
      .mine()
      .then(setCourses)
      .finally(() => setIsLoading(false));
  }, [ready]);

  if (!ready) return null;

  return (
    <div className="mx-auto max-w-4xl px-4 py-10 sm:px-6">
      <div className="flex items-center justify-between">
        <h1 className="font-display text-2xl font-bold">Khoá học của tôi</h1>
        <Link href="/instructor/courses/new">
          <Button>
            <Plus className="size-4" /> Tạo khoá học
          </Button>
        </Link>
      </div>

      {isLoading ? (
        <div className="mt-6 flex flex-col gap-3">
          <Skeleton className="h-20 w-full" />
          <Skeleton className="h-20 w-full" />
        </div>
      ) : courses.length === 0 ? (
        <div className="mt-6">
          <EmptyState
            icon={BookOpen}
            title="Bạn chưa có khoá học nào"
            description="Tạo khoá học đầu tiên để bắt đầu giảng dạy trên Unideas."
            action={
              <Link href="/instructor/courses/new">
                <Button>Tạo khoá học</Button>
              </Link>
            }
          />
        </div>
      ) : (
        <div className="mt-6 flex flex-col gap-3">
          {courses.map((course) => (
            <Card key={course.uuid}>
              <CardContent className="flex items-center justify-between gap-4 p-5">
                <div>
                  <div className="flex items-center gap-2">
                    <p className="font-display font-semibold">{course.title}</p>
                    <CourseStatusBadge status={course.status} />
                  </div>
                  <p className="mt-1 text-sm text-muted-foreground">
                    {course.isFree ? "Miễn phí" : formatMoney(course.price, course.currency)}
                    {course.categoryName && ` · ${course.categoryName}`}
                  </p>
                </div>
                <Link href={`/instructor/courses/${course.uuid}`}>
                  <Button variant="outline">
                    <Pencil className="size-4" /> Quản lý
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
