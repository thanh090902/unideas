"use client";

import { useEffect, useState } from "react";
import axios from "axios";
import toast from "react-hot-toast";
import { Plus, Trash2, X } from "lucide-react";
import { quizApi, type QuizQuestionPayload } from "@/lib/api/quiz";
import { apiErrorMessage } from "@/lib/axiosClient";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";

function blankQuestion(): QuizQuestionPayload {
  return { questionText: "", options: ["", ""], correctOptionIndex: 0 };
}

// UI for an instructor to add/edit a quiz for one video - fun, lightweight, no cap on the number of questions.
export function QuizBuilder({
  courseUuid,
  videoId,
  onClose,
}: {
  courseUuid: string;
  videoId: number;
  onClose: () => void;
}) {
  const [title, setTitle] = useState("");
  const [questions, setQuestions] = useState<QuizQuestionPayload[]>([blankQuestion()]);
  const [isLoading, setIsLoading] = useState(true);
  const [isSaving, setIsSaving] = useState(false);

  useEffect(() => {
    let cancelled = false;
    quizApi
      .get(courseUuid, videoId)
      .then((quiz) => {
        if (cancelled) return;
        setTitle(quiz.title);
        setQuestions(
          quiz.questions.map((q) => ({
            questionText: q.questionText,
            options: q.options,
            correctOptionIndex: 0, // The backend doesn't return correctOptionIndex - the instructor re-picks it if they want to edit.
          }))
        );
      })
      .catch((err) => {
        // Not having a quiz for this video yet is normal, not an error - start with a blank form.
        if (!(axios.isAxiosError(err) && err.response?.status === 404)) {
          toast.error(apiErrorMessage(err, "Could not load quiz"));
        }
      })
      .finally(() => !cancelled && setIsLoading(false));
    return () => {
      cancelled = true;
    };
  }, [courseUuid, videoId]);

  function updateQuestion(idx: number, patch: Partial<QuizQuestionPayload>) {
    setQuestions((prev) => prev.map((q, i) => (i === idx ? { ...q, ...patch } : q)));
  }

  function updateOption(qIdx: number, optIdx: number, value: string) {
    setQuestions((prev) =>
      prev.map((q, i) => (i === qIdx ? { ...q, options: q.options.map((o, j) => (j === optIdx ? value : o)) } : q))
    );
  }

  function addOption(qIdx: number) {
    setQuestions((prev) => prev.map((q, i) => (i === qIdx && q.options.length < 6 ? { ...q, options: [...q.options, ""] } : q)));
  }

  function removeOption(qIdx: number, optIdx: number) {
    setQuestions((prev) =>
      prev.map((q, i) => {
        if (i !== qIdx || q.options.length <= 2) return q;
        const options = q.options.filter((_, j) => j !== optIdx);
        const correctOptionIndex = q.correctOptionIndex >= options.length ? 0 : q.correctOptionIndex;
        return { ...q, options, correctOptionIndex };
      })
    );
  }

  function addQuestion() {
    setQuestions((prev) => [...prev, blankQuestion()]);
  }

  function removeQuestion(idx: number) {
    setQuestions((prev) => (prev.length > 1 ? prev.filter((_, i) => i !== idx) : prev));
  }

  async function handleSave() {
    setIsSaving(true);
    try {
      await quizApi.createOrUpdate(courseUuid, videoId, { title, questions });
      toast.success("Quiz saved");
      onClose();
    } catch (err) {
      toast.error(apiErrorMessage(err, "Could not save quiz"));
    } finally {
      setIsSaving(false);
    }
  }

  if (isLoading) {
    return <div className="rounded-lg border border-border p-4 text-sm text-muted-foreground">Loading quiz...</div>;
  }

  return (
    <div className="flex flex-col gap-4 rounded-lg border border-border bg-muted/40 p-4">
      <div className="flex items-center justify-between">
        <Label htmlFor={`quiz-title-${videoId}`}>Quiz title</Label>
        <button onClick={onClose} className="rounded-md p-1 text-muted-foreground hover:bg-muted" aria-label="Close quiz editor">
          <X className="size-4" />
        </button>
      </div>
      <Input id={`quiz-title-${videoId}`} value={title} onChange={(e) => setTitle(e.target.value)} placeholder="e.g. Quick check: variables" />

      {questions.map((q, qIdx) => (
        <div key={qIdx} className="flex flex-col gap-2.5 rounded-lg border border-border bg-card p-3.5">
          <div className="flex items-center justify-between">
            <Label>Question {qIdx + 1}</Label>
            {questions.length > 1 && (
              <button onClick={() => removeQuestion(qIdx)} className="text-muted-foreground hover:text-destructive" aria-label="Remove question">
                <Trash2 className="size-3.5" />
              </button>
            )}
          </div>
          <Textarea
            value={q.questionText}
            onChange={(e) => updateQuestion(qIdx, { questionText: e.target.value })}
            placeholder="Question text"
            rows={2}
          />
          <div className="flex flex-col gap-1.5">
            {q.options.map((opt, optIdx) => (
              <div key={optIdx} className="flex items-center gap-2">
                <input
                  type="radio"
                  name={`correct-${qIdx}`}
                  checked={q.correctOptionIndex === optIdx}
                  onChange={() => updateQuestion(qIdx, { correctOptionIndex: optIdx })}
                  className="size-4 shrink-0 accent-primary"
                  aria-label={`Mark option ${optIdx + 1} as correct`}
                />
                <Input
                  value={opt}
                  onChange={(e) => updateOption(qIdx, optIdx, e.target.value)}
                  placeholder={`Option ${optIdx + 1}`}
                  className="flex-1"
                />
                {q.options.length > 2 && (
                  <button onClick={() => removeOption(qIdx, optIdx)} className="text-muted-foreground hover:text-destructive" aria-label="Remove option">
                    <X className="size-3.5" />
                  </button>
                )}
              </div>
            ))}
            {q.options.length < 6 && (
              <Button type="button" variant="ghost" size="sm" onClick={() => addOption(qIdx)} className="self-start">
                <Plus className="size-3.5" /> Add option
              </Button>
            )}
          </div>
          <p className="text-xs text-muted-foreground">Select the radio button next to the correct answer.</p>
        </div>
      ))}

      <Button type="button" variant="outline" onClick={addQuestion} className="self-start">
        <Plus className="size-4" /> Add question
      </Button>

      <Button
        onClick={handleSave}
        disabled={isSaving || !title.trim() || questions.some((q) => !q.questionText.trim() || q.options.some((o) => !o.trim()))}
        className="self-start"
      >
        {isSaving ? "Saving..." : "Save quiz"}
      </Button>
    </div>
  );
}
