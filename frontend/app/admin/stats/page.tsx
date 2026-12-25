"use client";

import { useEffect, useState } from "react";
import toast from "react-hot-toast";
import { BookOpen, Users, GraduationCap, MessagesSquare, Star, Download, Loader2 } from "lucide-react";
import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from "recharts";
import { adminStatsApi } from "@/lib/api/adminStats";
import { apiErrorMessage } from "@/lib/axiosClient";
import { useRequireRole } from "@/hooks/useRequireRole";
import { AdminNav } from "@/components/AdminNav";
import { StatCard } from "@/components/ui/stat-card";
import { RatingStars } from "@/components/course/RatingStars";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { EmptyState } from "@/components/EmptyState";
import { cn } from "@/lib/utils";
import type { AdminOverviewResponse, CourseStatsResponse } from "@/lib/types";

// Kept in sync with ACCENT in EmailTemplateBuilder/AdminStatsReportBuilder (backend) - a single hue
// is enough for a 1-series chart (no need for a categorical color palette, see the dataviz skill).
const CHART_COLOR = "#e0984a";

type SortKey = "memberCount" | "postCount" | "avgRating";

const SORT_LABELS: Record<SortKey, string> = {
  memberCount: "Members",
  postCount: "Posts",
  avgRating: "Rating",
};

export default function AdminStatsPage() {
  const { ready } = useRequireRole(["ADMIN"]);
  const [overview, setOverview] = useState<AdminOverviewResponse | null>(null);
  const [courses, setCourses] = useState<CourseStatsResponse[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [isExporting, setIsExporting] = useState(false);
  const [sortKey, setSortKey] = useState<SortKey>("memberCount");

  useEffect(() => {
    if (!ready) return;
    setIsLoading(true);
    Promise.all([adminStatsApi.overview(), adminStatsApi.courses()])
      .then(([overviewRes, coursesRes]) => {
        setOverview(overviewRes);
        setCourses(coursesRes);
      })
      .catch((err) => toast.error(apiErrorMessage(err, "Could not load statistics")))
      .finally(() => setIsLoading(false));
  }, [ready]);

  async function handleExport() {
    setIsExporting(true);
    try {
      await adminStatsApi.downloadReportPdf();
    } catch (err) {
      toast.error(apiErrorMessage(err, "Could not export the report"));
    } finally {
      setIsExporting(false);
    }
  }

  if (!ready) return null;

  const sortedCourses = [...courses].sort((a, b) => b[sortKey] - a[sortKey]);

  return (
    <div className="mx-auto max-w-6xl px-4 py-10 sm:px-6">
      <AdminNav />

      <div className="flex items-center justify-between gap-3">
        <h1 className="font-display text-2xl font-bold">Platform statistics</h1>
        <Button onClick={handleExport} disabled={isExporting || isLoading}>
          {isExporting ? <Loader2 className="size-4 animate-spin" /> : <Download className="size-4" />}
          Export PDF
        </Button>
      </div>

      {isLoading || !overview ? (
        <div className="mt-6 grid gap-4 sm:grid-cols-2 lg:grid-cols-5">
          {Array.from({ length: 5 }).map((_, i) => (
            <Skeleton key={i} className="h-24 w-full" />
          ))}
        </div>
      ) : (
        <>
          <div className="mt-6 grid gap-4 sm:grid-cols-2 lg:grid-cols-5">
            <StatCard label="Courses" value={overview.totalCourses} icon={BookOpen} />
            <StatCard label="Students" value={overview.totalStudents} icon={Users} />
            <StatCard label="Instructors" value={overview.totalInstructors} icon={GraduationCap} />
            <StatCard label="Discussion posts" value={overview.totalPosts} icon={MessagesSquare} />
            <StatCard
              label="Platform avg. rating"
              value={overview.totalRatings > 0 ? `${overview.platformAvgRating.toFixed(1)} / 5` : "—"}
              icon={Star}
            />
          </div>

          <div className="mt-8 grid gap-6 lg:grid-cols-2">
            <ChartCard title="Top courses by members" data={overview.topByMembers} dataKey="memberCount" />
            <ChartCard title="Top courses by posts" data={overview.topByPosts} dataKey="postCount" />
          </div>

          <div className="mt-8">
            <h2 className="mb-3 font-display text-lg font-bold">Most loved courses</h2>
            {overview.topRated.length === 0 ? (
              <EmptyState
                icon={Star}
                title="Not enough ratings yet"
                description="A course needs at least a few student ratings before it can be ranked here."
              />
            ) : (
              <div className="divide-y divide-border rounded-xl border border-border">
                {overview.topRated.map((course, idx) => (
                  <div key={course.courseUuid} className="flex items-center gap-3 px-4 py-3">
                    <span className="w-6 font-display text-sm font-bold text-primary">#{idx + 1}</span>
                    <span className="flex-1 text-sm font-medium">{course.title}</span>
                    <RatingStars value={course.avgRating} />
                    <span className="w-28 text-right text-xs text-muted-foreground">
                      {course.avgRating.toFixed(1)} ({course.ratingCount})
                    </span>
                  </div>
                ))}
              </div>
            )}
          </div>

          <div className="mt-8">
            <div className="mb-3 flex items-center justify-between">
              <h2 className="font-display text-lg font-bold">All courses</h2>
              <div className="flex gap-1">
                {(Object.keys(SORT_LABELS) as SortKey[]).map((key) => (
                  <button
                    key={key}
                    type="button"
                    onClick={() => setSortKey(key)}
                    className={cn(
                      "rounded-md px-2.5 py-1 text-xs font-medium transition-colors",
                      sortKey === key ? "bg-primary/15 text-primary" : "text-muted-foreground hover:bg-muted"
                    )}
                  >
                    {SORT_LABELS[key]}
                  </button>
                ))}
              </div>
            </div>
            {sortedCourses.length === 0 ? (
              <EmptyState icon={BookOpen} title="No courses yet" />
            ) : (
              <div className="overflow-x-auto rounded-xl border border-border">
                <table className="w-full text-sm">
                  <thead className="bg-muted text-left text-xs uppercase text-muted-foreground">
                    <tr>
                      <th className="px-4 py-2.5 font-medium">Course</th>
                      <th className="px-4 py-2.5 font-medium">Instructor</th>
                      <th className="px-4 py-2.5 text-right font-medium">Members</th>
                      <th className="px-4 py-2.5 text-right font-medium">Posts</th>
                      <th className="px-4 py-2.5 text-right font-medium">Rating</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-border">
                    {sortedCourses.map((course) => (
                      <tr key={course.courseUuid}>
                        <td className="px-4 py-2.5 font-medium">{course.title}</td>
                        <td className="px-4 py-2.5 text-muted-foreground">{course.instructorName}</td>
                        <td className="px-4 py-2.5 text-right font-mono">{course.memberCount}</td>
                        <td className="px-4 py-2.5 text-right font-mono">{course.postCount}</td>
                        <td className="px-4 py-2.5 text-right font-mono">
                          {course.ratingCount > 0 ? `${course.avgRating.toFixed(1)} / 5` : "—"}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </>
      )}
    </div>
  );
}

function ChartCard({
  title,
  data,
  dataKey,
}: {
  title: string;
  data: CourseStatsResponse[];
  dataKey: "memberCount" | "postCount";
}) {
  return (
    <div className="rounded-xl border border-border bg-card p-5">
      <h3 className="mb-4 font-display text-base font-semibold">{title}</h3>
      {data.length === 0 ? (
        <p className="text-sm text-muted-foreground">No data yet.</p>
      ) : (
        <div className="h-64">
          <ResponsiveContainer width="100%" height="100%">
            <BarChart data={data} layout="vertical" margin={{ left: 8, right: 16 }}>
              <CartesianGrid horizontal={false} stroke="hsl(var(--border))" />
              <XAxis type="number" allowDecimals={false} tick={{ fontSize: 11 }} stroke="hsl(var(--muted-foreground))" />
              <YAxis
                type="category"
                dataKey="title"
                width={140}
                tick={{ fontSize: 11 }}
                stroke="hsl(var(--muted-foreground))"
                tickFormatter={(value: string) => (value.length > 18 ? `${value.slice(0, 18)}…` : value)}
              />
              <Tooltip
                cursor={{ fill: "hsl(var(--muted))" }}
                contentStyle={{ fontSize: 12, borderRadius: 8, border: "1px solid hsl(var(--border))" }}
              />
              <Bar dataKey={dataKey} fill={CHART_COLOR} radius={[0, 4, 4, 0]} barSize={18} />
            </BarChart>
          </ResponsiveContainer>
        </div>
      )}
    </div>
  );
}
