"use client";

import { useEffect, useState } from "react";
import toast from "react-hot-toast";
import { AlertTriangle, X } from "lucide-react";
import { examApi } from "@/lib/api/exam";
import { apiErrorMessage } from "@/lib/axiosClient";
import type { ExamAttemptSummaryResponse } from "@/lib/types";

// Dashboard for the instructor to see the score + count of suspicious events (switched tabs/exited
// fullscreen) per attempt - DISPLAY ONLY, letting the instructor decide; nothing auto-voids an attempt (see ExamProctorEventEntity).
export function ExamAttemptsDashboard({ examUuid, onClose }: { examUuid: string; onClose: () => void }) {
  const [attempts, setAttempts] = useState<ExamAttemptSummaryResponse[] | null>(null);

  useEffect(() => {
    let cancelled = false;
    examApi
      .instructorAttempts(examUuid)
      .then((data) => !cancelled && setAttempts(data))
      .catch((err) => toast.error(apiErrorMessage(err, "Could not load attempts")));
    return () => {
      cancelled = true;
    };
  }, [examUuid]);

  return (
    <div className="rounded-lg border border-border bg-muted/40 p-4">
      <div className="mb-3 flex items-center justify-between">
        <p className="text-sm font-medium">Attempts</p>
        <button onClick={onClose} className="rounded-md p-1 text-muted-foreground hover:bg-muted" aria-label="Close attempts dashboard">
          <X className="size-4" />
        </button>
      </div>

      {attempts === null ? (
        <p className="text-sm text-muted-foreground">Loading...</p>
      ) : attempts.length === 0 ? (
        <p className="text-sm text-muted-foreground">No one has attempted this exam yet.</p>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-sm">
            <thead>
              <tr className="border-b border-border text-left text-xs uppercase tracking-wide text-muted-foreground">
                <th className="pb-2 pr-3">Student</th>
                <th className="pb-2 pr-3">Status</th>
                <th className="pb-2 pr-3">Score</th>
                <th className="pb-2 pr-3">Suspicious activity</th>
                <th className="pb-2">Submitted</th>
              </tr>
            </thead>
            <tbody>
              {attempts.map((a, i) => (
                <tr key={i} className="border-b border-border/60 last:border-0">
                  <td className="py-2 pr-3">{a.studentFullName}</td>
                  <td className="py-2 pr-3">{a.status.replace("_", " ")}</td>
                  <td className="py-2 pr-3">
                    {a.scorePercent === null ? (
                      "—"
                    ) : (
                      <span className={a.passed ? "text-success" : "text-destructive"}>
                        {a.scorePercent}% {a.passed ? "(passed)" : "(failed)"}
                      </span>
                    )}
                  </td>
                  <td className="py-2 pr-3">
                    {a.tabHiddenCount + a.fullscreenExitCount > 0 ? (
                      <span className="inline-flex items-center gap-1 text-amber-600 dark:text-amber-400">
                        <AlertTriangle className="size-3.5" />
                        {a.tabHiddenCount} tab switch, {a.fullscreenExitCount} fullscreen exit
                      </span>
                    ) : (
                      <span className="text-muted-foreground">None</span>
                    )}
                  </td>
                  <td className="py-2 text-muted-foreground">
                    {a.submittedAt ? new Date(a.submittedAt).toLocaleString() : "—"}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
