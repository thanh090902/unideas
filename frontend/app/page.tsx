"use client";

import { useEffect, useState } from "react";
import { Search, BookOpen } from "lucide-react";
import { coursesApi } from "@/lib/api/courses";
import { categoriesApi } from "@/lib/api/categories";
import { apiErrorMessage } from "@/lib/axiosClient";
import { CourseCard } from "@/components/CourseCard";
import { EmptyState } from "@/components/EmptyState";
import { Skeleton } from "@/components/ui/skeleton";
import { Input } from "@/components/ui/input";
import { Button } from "@/components/ui/button";
import { Checkbox } from "@/components/ui/checkbox";
import { cn } from "@/lib/utils";
import type { CategoryResponse, CourseSummaryResponse } from "@/lib/types";
import toast from "react-hot-toast";

const PAGE_SIZE = 9;

export default function HomePage() {
  const [categories, setCategories] = useState<CategoryResponse[]>([]);
  const [activeCategory, setActiveCategory] = useState<number | null>(null);
  const [keyword, setKeyword] = useState("");
  const [searchInput, setSearchInput] = useState("");
  const [courses, setCourses] = useState<CourseSummaryResponse[]>([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [isLoading, setIsLoading] = useState(true);
  const [freeOnly, setFreeOnly] = useState(false);

  const visibleCourses = freeOnly ? courses.filter((c) => c.isFree) : courses;

  useEffect(() => {
    categoriesApi.list().then(setCategories).catch(() => {});
  }, []);

  useEffect(() => {
    setIsLoading(true);
    coursesApi
      .search({ keyword, category: activeCategory, page, size: PAGE_SIZE })
      .then((res) => {
        setCourses(res.content);
        setTotalPages(res.totalPages);
      })
      .catch((err) => toast.error(apiErrorMessage(err, "Không tải được danh sách khoá học")))
      .finally(() => setIsLoading(false));
  }, [keyword, activeCategory, page]);

  function handleSearchSubmit(e: React.FormEvent) {
    e.preventDefault();
    setPage(0);
    setKeyword(searchInput.trim());
  }

  return (
    <div>
      <section className="border-b border-border bg-gradient-to-b from-accent/40 to-transparent">
        <div className="mx-auto max-w-6xl px-4 py-16 sm:px-6 sm:py-24">
          <p className="mb-3 text-sm font-semibold uppercase tracking-widest text-primary">Unideas</p>
          <h1 className="max-w-2xl text-balance font-display text-4xl font-extrabold leading-[1.1] sm:text-5xl">
            Học kỹ năng mới, được xác thực bằng chứng chỉ số.
          </h1>
          <p className="mt-4 max-w-xl text-base text-muted-foreground sm:text-lg">
            Khoá học từ giảng viên thật, tiến độ theo dõi theo từng bài giảng, thanh toán an toàn qua Stripe.
          </p>

          <form onSubmit={handleSearchSubmit} className="mt-8 flex max-w-lg gap-2">
            <div className="relative flex-1">
              <Search className="pointer-events-none absolute left-3.5 top-1/2 size-4 -translate-y-1/2 text-muted-foreground" />
              <Input
                value={searchInput}
                onChange={(e) => setSearchInput(e.target.value)}
                placeholder="Tìm khoá học, chủ đề..."
                className="pl-10"
              />
            </div>
            <Button type="submit">Tìm kiếm</Button>
          </form>
        </div>
      </section>

      <section className="mx-auto max-w-6xl px-4 py-10 sm:px-6">
        <div className="mb-8 flex flex-wrap gap-2">
          <CategoryPill
            active={activeCategory === null}
            label="Tất cả"
            onClick={() => {
              setActiveCategory(null);
              setPage(0);
            }}
          />
          {categories.map((cat) => (
            <CategoryPill
              key={cat.id}
              active={activeCategory === cat.id}
              label={cat.name}
              onClick={() => {
                setActiveCategory(cat.id);
                setPage(0);
              }}
            />
          ))}
        </div>

        <label className="mb-6 flex w-fit cursor-pointer items-center gap-2 text-sm text-muted-foreground">
          <Checkbox checked={freeOnly} onChange={(e) => setFreeOnly(e.target.checked)} />
          Chỉ hiện khoá học miễn phí
        </label>

        {isLoading ? (
          <div className="grid grid-cols-1 gap-5 sm:grid-cols-2 lg:grid-cols-3">
            {Array.from({ length: 6 }).map((_, i) => (
              <Skeleton key={i} className="aspect-[4/5] w-full" />
            ))}
          </div>
        ) : visibleCourses.length === 0 ? (
          <EmptyState
            icon={BookOpen}
            title="Không tìm thấy khoá học nào"
            description="Thử từ khoá khác, chọn danh mục khác, hoặc bỏ lọc miễn phí."
          />
        ) : (
          <>
            <div className="grid grid-cols-1 gap-5 sm:grid-cols-2 lg:grid-cols-3">
              {visibleCourses.map((course) => (
                <CourseCard key={course.uuid} course={course} />
              ))}
            </div>

            {!freeOnly && totalPages > 1 && (
              <div className="mt-10 flex items-center justify-center gap-3">
                <Button variant="outline" disabled={page === 0} onClick={() => setPage((p) => p - 1)}>
                  Trước
                </Button>
                <span className="text-sm text-muted-foreground">
                  Trang {page + 1} / {totalPages}
                </span>
                <Button
                  variant="outline"
                  disabled={page >= totalPages - 1}
                  onClick={() => setPage((p) => p + 1)}
                >
                  Sau
                </Button>
              </div>
            )}
          </>
        )}
      </section>
    </div>
  );
}

function CategoryPill({ label, active, onClick }: { label: string; active: boolean; onClick: () => void }) {
  return (
    <button
      onClick={onClick}
      className={cn(
        "rounded-full border px-4 py-1.5 text-sm font-medium transition-colors",
        active
          ? "border-primary bg-primary text-primary-foreground"
          : "border-border bg-card text-muted-foreground hover:text-foreground"
      )}
    >
      {label}
    </button>
  );
}
