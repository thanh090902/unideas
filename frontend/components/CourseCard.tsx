import Link from "next/link";
import { BookOpen } from "lucide-react";
import { Card, CardContent } from "@/components/ui/card";
import { Badge } from "@/components/ui/badge";
import { formatMoney, cn } from "@/lib/utils";
import type { CourseSummaryResponse } from "@/lib/types";

const GRADIENTS = [
  "from-primary/40 to-accent",
  "from-success/30 to-primary/20",
  "from-accent to-primary/30",
];

function gradientFor(seed: string) {
  const idx = seed.charCodeAt(0) % GRADIENTS.length;
  return GRADIENTS[idx];
}

export function CourseCard({ course }: { course: CourseSummaryResponse }) {
  return (
    <Link href={`/courses/${course.uuid}`} className="group block">
      <Card className="h-full overflow-hidden transition-shadow group-hover:shadow-md">
        <div
          className={cn(
            "flex aspect-video items-center justify-center bg-gradient-to-br",
            gradientFor(course.title)
          )}
        >
          {course.thumbnailUrl ? (
            // eslint-disable-next-line @next/next/no-img-element
            <img src={course.thumbnailUrl} alt={course.title} className="h-full w-full object-cover" />
          ) : (
            <BookOpen className="size-10 text-foreground/30" />
          )}
        </div>
        <CardContent className="flex flex-col gap-2 p-4">
          {course.categoryName && (
            <span className="text-xs font-medium uppercase tracking-wide text-muted-foreground">
              {course.categoryName}
            </span>
          )}
          <h3 className="font-display text-base font-semibold leading-snug text-balance group-hover:text-primary">
            {course.title}
          </h3>
          <p className="text-sm text-muted-foreground">{course.instructorName}</p>
          <div className="mt-1 flex items-center justify-between">
            {course.isFree ? (
              <Badge variant="success">Miễn phí</Badge>
            ) : (
              <span className="font-display text-sm font-bold text-foreground">
                {formatMoney(course.price, course.currency)}
              </span>
            )}
          </div>
        </CardContent>
      </Card>
    </Link>
  );
}
