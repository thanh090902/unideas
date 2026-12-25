"use client";

import { useEffect, useRef, useState, use as usePromise } from "react";
import Link from "next/link";
import toast from "react-hot-toast";
import { AlertTriangle, ArrowLeft, CheckCircle2, Clock, XCircle } from "lucide-react";
import { examApi } from "@/lib/api/exam";
import { apiErrorMessage } from "@/lib/axiosClient";
import { useRequireRole } from "@/hooks/useRequireRole";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from "@/components/ui/card";
import type { ExamListItemResponse, ExamQuestionViewResponse } from "@/lib/types";

type AttemptState = {
  attemptUuid: string;
  expiresAt: string;
  question: ExamQuestionViewResponse;
  questionNumber: number;
  totalQuestions: number;
};

type ResultState = {
  scorePercent: number;
  passed: boolean;
  correctCount: number;
  totalCount: number;
};

// Page for taking the midterm/final exam (Module 08 part 2): the server computes the time (expiresAt),
// answering is one question at a time with no going back, and suspicious behavior (switching tabs/exiting
// fullscreen/copy/paste) is logged for the instructor to review later - nothing is auto-voided here, only the backend records it (see ExamAttemptsDashboard).
export default function CourseExamsPage({ params }: { params: Promise<{ uuid: string }> }) {
  const { uuid } = usePromise(params);
  const { ready } = useRequireRole(["STUDENT"]);

  const [exams, setExams] = useState<ExamListItemResponse[] | null>(null);
  const [attempt, setAttempt] = useState<AttemptState | null>(null);
  const [selectedOption, setSelectedOption] = useState<number | null>(null);
  const [isSubmittingAnswer, setIsSubmittingAnswer] = useState(false);
  const [result, setResult] = useState<ResultState | null>(null);
  const [secondsLeft, setSecondsLeft] = useState(0);

  const attemptRef = useRef<AttemptState | null>(null);
  const submittingRef = useRef(false);

  function loadExams() {
    examApi
      .list(uuid)
      .then(setExams)
      .catch((err) => toast.error(apiErrorMessage(err, "Could not load exams")));
  }

  useEffect(() => {
    if (!ready) return;
    loadExams();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [ready, uuid]);

  useEffect(() => {
    attemptRef.current = attempt;
  }, [attempt]);

  // Countdown based on the exact expiresAt the server returns - never trust the client machine's clock to compute the time remaining.
  useEffect(() => {
    if (!attempt) return;
    function tick() {
      const remaining = Math.max(0, Math.floor((new Date(attempt!.expiresAt).getTime() - Date.now()) / 1000));
      setSecondsLeft(remaining);
      if (remaining === 0 && !submittingRef.current) {
        finishAttempt(attempt!.attemptUuid);
      }
    }
    tick();
    const interval = setInterval(tick, 1000);
    return () => clearInterval(interval);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [attempt?.attemptUuid, attempt?.expiresAt]);

  // Log suspicious behavior while the attempt is in progress (fire-and-forget, doesn't block the attempt).
  useEffect(() => {
    if (!attempt) return;

    function onVisibilityChange() {
      if (document.hidden && attemptRef.current) {
        examApi.proctorEvent(attemptRef.current.attemptUuid, "TAB_HIDDEN");
      }
    }
    function onFullscreenChange() {
      if (!document.fullscreenElement && attemptRef.current) {
        examApi.proctorEvent(attemptRef.current.attemptUuid, "FULLSCREEN_EXIT");
      }
    }
    function onCopy() {
      if (attemptRef.current) examApi.proctorEvent(attemptRef.current.attemptUuid, "COPY_ATTEMPT");
    }
    function onPaste() {
      if (attemptRef.current) examApi.proctorEvent(attemptRef.current.attemptUuid, "PASTE_ATTEMPT");
    }

    document.addEventListener("visibilitychange", onVisibilityChange);
    document.addEventListener("fullscreenchange", onFullscreenChange);
    document.addEventListener("copy", onCopy);
    document.addEventListener("paste", onPaste);
    return () => {
      document.removeEventListener("visibilitychange", onVisibilityChange);
      document.removeEventListener("fullscreenchange", onFullscreenChange);
      document.removeEventListener("copy", onCopy);
      document.removeEventListener("paste", onPaste);
    };
  }, [attempt?.attemptUuid]);

  async function handleStart(examUuid: string) {
    try {
      const res = await examApi.start(examUuid);
      setAttempt({
        attemptUuid: res.attemptUuid,
        expiresAt: res.expiresAt,
        question: res.currentQuestion,
        questionNumber: res.questionNumber,
        totalQuestions: res.totalQuestions,
      });
      setSelectedOption(null);
      setResult(null);
      document.documentElement.requestFullscreen?.().catch(() => {
        // The browser may refuse (e.g. not triggered by a real user gesture) - don't block the attempt over this.
      });
    } catch (err) {
      toast.error(apiErrorMessage(err, "Could not start exam"));
    }
  }

  async function finishAttempt(attemptUuid: string) {
    submittingRef.current = true;
    try {
      const res = await examApi.submit(attemptUuid);
      setResult(res);
      setAttempt(null);
      document.fullscreenElement && document.exitFullscreen?.().catch(() => {});
      loadExams();
    } catch (err) {
      toast.error(apiErrorMessage(err, "Could not submit exam"));
    } finally {
      submittingRef.current = false;
    }
  }

  async function handleNext() {
    if (!attempt || selectedOption === null) return;
    setIsSubmittingAnswer(true);
    try {
      const res = await examApi.answer(attempt.attemptUuid, selectedOption);
      if (res.finished || !res.nextQuestion) {
        await finishAttempt(attempt.attemptUuid);
        return;
      }
      setAttempt({ ...attempt, question: res.nextQuestion, questionNumber: res.questionNumber, totalQuestions: res.totalQuestions });
      setSelectedOption(null);
    } catch (err) {
      toast.error(apiErrorMessage(err, "Could not record answer"));
    } finally {
      setIsSubmittingAnswer(false);
    }
  }

  if (!ready || exams === null) {
    return (
      <div className="mx-auto max-w-3xl px-4 py-10 sm:px-6">
        <Skeleton className="mb-4 h-8 w-1/2" />
        <Skeleton className="h-40 w-full" />
      </div>
    );
  }

  // ================= RESULT =================
  if (result) {
    return (
      <div className="mx-auto flex max-w-lg flex-col items-center gap-4 px-4 py-20 text-center sm:px-6">
        {result.passed ? (
          <CheckCircle2 className="size-10 text-success" />
        ) : (
          <XCircle className="size-10 text-destructive" />
        )}
        <h1 className="font-display text-xl font-bold">{result.passed ? "You passed!" : "Not quite — you didn't pass"}</h1>
        <p className="text-muted-foreground">
          Score: <span className="font-semibold text-foreground">{result.scorePercent}%</span> ({result.correctCount}/{result.totalCount} correct)
        </p>
        <Button onClick={() => setResult(null)}>Back to exams</Button>
      </div>
    );
  }

  // ================= IN PROGRESS =================
  if (attempt) {
    const minutes = String(Math.floor(secondsLeft / 60)).padStart(2, "0");
    const seconds = String(secondsLeft % 60).padStart(2, "0");
    return (
      <div className="mx-auto max-w-2xl px-4 py-10 sm:px-6">
        <div className="mb-6 flex items-center justify-between">
          <p className="text-sm text-muted-foreground">
            Question {attempt.questionNumber} of {attempt.totalQuestions}
          </p>
          <div className="flex items-center gap-1.5 rounded-full border border-border px-3 py-1 text-sm font-medium tabular-nums">
            <Clock className="size-3.5" /> {minutes}:{seconds}
          </div>
        </div>

        <Card>
          <CardContent className="pt-6">
            <fieldset className="flex flex-col gap-3">
              <legend className="mb-2 text-base font-medium">{attempt.question.questionText}</legend>
              {attempt.question.options.map((option, optIdx) => (
                <label
                  key={optIdx}
                  className={`flex cursor-pointer items-center gap-2.5 rounded-lg border px-3.5 py-2.5 text-sm transition-colors ${
                    selectedOption === optIdx ? "border-primary bg-accent" : "border-input hover:bg-muted"
                  }`}
                >
                  <input
                    type="radio"
                    name="exam-answer"
                    checked={selectedOption === optIdx}
                    onChange={() => setSelectedOption(optIdx)}
                    className="size-4 shrink-0 accent-primary"
                  />
                  <span>{option}</span>
                </label>
              ))}
            </fieldset>
          </CardContent>
        </Card>

        <div className="mt-4 flex items-center justify-between gap-3">
          <p className="flex items-center gap-1.5 text-xs text-muted-foreground">
            <AlertTriangle className="size-3.5" /> You can&apos;t go back to a previous question once you move on.
          </p>
          <Button onClick={handleNext} disabled={selectedOption === null || isSubmittingAnswer}>
            {isSubmittingAnswer
              ? "Saving..."
              : attempt.questionNumber === attempt.totalQuestions
                ? "Submit exam"
                : "Next question"}
          </Button>
        </div>
      </div>
    );
  }

  // ================= LIST =================
  return (
    <div className="mx-auto max-w-2xl px-4 py-10 sm:px-6">
      <Link href={`/learn/${uuid}`} className="mb-6 inline-flex items-center gap-1.5 text-sm text-muted-foreground hover:text-foreground">
        <ArrowLeft className="size-4" /> Back to course
      </Link>
      <h1 className="mb-6 font-display text-xl font-bold">Exams</h1>

      {exams.length === 0 ? (
        <p className="text-sm text-muted-foreground">This course doesn&apos;t have any exams yet.</p>
      ) : (
        <div className="flex flex-col gap-4">
          {exams.map((item) => (
            <Card key={item.exam.uuid}>
              <CardHeader>
                <CardTitle className="flex items-center justify-between text-base">
                  <span>
                    {item.exam.type === "MIDTERM" ? "Midterm" : "Final"} — {item.exam.title}
                  </span>
                  {item.passed && <span className="text-xs font-medium text-success">Passed</span>}
                </CardTitle>
                <CardDescription>
                  {item.exam.timeLimitMinutes} min · pass at {item.exam.passingScorePercent}% · {item.exam.questionsPerAttempt} questions ·{" "}
                  {item.attemptsUsed}/{item.exam.maxAttempts} attempts used
                  {item.bestScorePercent !== null && <> · best score {item.bestScorePercent}%</>}
                </CardDescription>
              </CardHeader>
              <CardContent>
                <Button onClick={() => handleStart(item.exam.uuid)} disabled={item.attemptsRemaining === 0}>
                  {item.attemptsRemaining === 0 ? "No attempts left" : item.attemptsUsed > 0 ? "Retake exam" : "Start exam"}
                </Button>
              </CardContent>
            </Card>
          ))}
        </div>
      )}
    </div>
  );
}
