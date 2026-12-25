"use client";

import { useEffect, useState } from "react";
import toast from "react-hot-toast";
import { Lock, PartyPopper, RotateCcw, Sparkles, X } from "lucide-react";
import { quizApi } from "@/lib/api/quiz";
import { apiErrorMessage } from "@/lib/axiosClient";
import { playChime } from "@/lib/playChime";
import { Button } from "@/components/ui/button";
import { cn } from "@/lib/utils";
import type { QuizAttemptResultResponse, QuizResponse } from "@/lib/types";

// End-of-lecture quiz: fun, no pressure about the SCORE - retake it as many times as you like, see
// the correct answer right away, with a sound/animation effect when correct (see lib/playChime.ts). But if a video
// has a quiz, it MUST be submitted at least once to unlock the next video (score doesn't matter, just attempting does) -
// see onSubmitted; the backend enforces this for real in CourseVideoServiceImpl.isQuizPending.
//
// Questions can always be previewed (not hidden) - but canSubmit=false (video not finished watching) locks the
// Submit button, explaining why. This is just the UX layer - the backend (QuizServiceImpl.submitAttempt) always
// re-checks video.completed itself before allowing a submission, it never trusts this state on the client alone.
export function QuizPanel({
  quiz,
  canSubmit,
  onClose,
  onSubmitted,
}: {
  quiz: QuizResponse;
  canSubmit: boolean;
  onClose: () => void;
  onSubmitted?: () => void;
}) {
  const [answers, setAnswers] = useState<Record<number, number>>({});
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [result, setResult] = useState<QuizAttemptResultResponse | null>(null);

  useEffect(() => {
    setAnswers({});
    setResult(null);
  }, [quiz.id]);

  const allAnswered = quiz.questions.every((q) => answers[q.id] !== undefined);

  async function handleSubmit() {
    setIsSubmitting(true);
    try {
      const res = await quizApi.submit(
        quiz.id,
        { answers: Object.entries(answers).map(([questionId, selectedOptionIndex]) => ({ questionId: Number(questionId), selectedOptionIndex })) }
      );
      setResult(res);
      playChime(res.scorePercent >= 70 ? "correct" : "wrong");
      toast.success(`🎉 You scored ${res.scorePercent}% - the next lecture is now unlocked!`);
      onSubmitted?.();
    } catch (err) {
      toast.error(apiErrorMessage(err, "Could not submit quiz"));
    } finally {
      setIsSubmitting(false);
    }
  }

  function retake() {
    setAnswers({});
    setResult(null);
  }

  return (
    <div className="rounded-xl border border-border bg-card p-5">
      <div className="mb-4 flex items-center justify-between">
        <div className="flex items-center gap-2">
          <Sparkles className="size-4 text-primary" />
          <h3 className="font-display text-base font-semibold">{quiz.title}</h3>
        </div>
        <button onClick={onClose} className="rounded-md p-1 text-muted-foreground hover:bg-muted" aria-label="Close quiz">
          <X className="size-4" />
        </button>
      </div>

      <div className="flex flex-col gap-5">
        {quiz.questions.map((q, qIdx) => {
          const resultForQuestion = result?.answers.find((a) => a.questionId === q.id);
          return (
            <fieldset key={q.id} className="flex flex-col gap-2">
              <legend className="mb-1 text-sm font-medium">
                {qIdx + 1}. {q.questionText}
              </legend>
              {q.options.map((option, optIdx) => {
                const isSelected = answers[q.id] === optIdx;
                const isCorrectOption = resultForQuestion && resultForQuestion.correctOptionIndex === optIdx;
                const isWrongSelected = resultForQuestion && isSelected && !resultForQuestion.correct;
                return (
                  <label
                    key={optIdx}
                    className={cn(
                      "flex cursor-pointer items-center gap-2.5 rounded-lg border px-3.5 py-2.5 text-sm transition-colors",
                      isSelected && !result ? "border-primary bg-accent" : "border-input hover:bg-muted",
                      result && isCorrectOption && "border-success bg-success/10",
                      result && isWrongSelected && "border-destructive bg-destructive/10",
                      !!result && "cursor-default"
                    )}
                  >
                    <span className="relative flex size-4 shrink-0 items-center justify-center rounded-full border border-input">
                      <input
                        type="radio"
                        name={`quiz-${quiz.id}-question-${q.id}`}
                        checked={isSelected}
                        disabled={!!result}
                        onChange={() => setAnswers((prev) => ({ ...prev, [q.id]: optIdx }))}
                        className="peer absolute inset-0 size-full cursor-pointer appearance-none disabled:cursor-default"
                      />
                      <span className="size-2 scale-0 rounded-full bg-primary transition-transform peer-checked:scale-100" />
                    </span>
                    <span className="flex-1">{option}</span>
                    {result && isCorrectOption && <span className="text-xs font-medium text-success">Correct</span>}
                  </label>
                );
              })}
            </fieldset>
          );
        })}

        {!result ? (
          <div className="flex flex-col gap-2">
            <Button onClick={handleSubmit} disabled={!allAnswered || isSubmitting || !canSubmit} className="self-start">
              {isSubmitting ? "Grading..." : "Submit answers"}
            </Button>
            {!canSubmit && (
              <p className="flex items-center gap-1.5 text-xs text-muted-foreground">
                <Lock className="size-3" /> Finish watching this lecture to unlock submission.
              </p>
            )}
          </div>
        ) : (
          <div className="flex items-center gap-3 rounded-lg bg-muted p-3.5">
            <PartyPopper className="size-5 shrink-0 text-primary" />
            <p className="flex-1 text-sm">
              You scored <span className="font-semibold">{result.scorePercent}%</span> — take it again anytime, no pressure.
            </p>
            <Button variant="outline" size="sm" onClick={retake}>
              <RotateCcw className="size-3.5" /> Retake
            </Button>
          </div>
        )}
      </div>
    </div>
  );
}
