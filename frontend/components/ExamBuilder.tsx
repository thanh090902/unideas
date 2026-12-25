"use client";

import { useEffect, useState } from "react";
import toast from "react-hot-toast";
import { Plus, Trash2, X } from "lucide-react";
import { examApi, type ExamQuestionPayload } from "@/lib/api/exam";
import { apiErrorMessage } from "@/lib/axiosClient";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";
import type { ExamType } from "@/lib/types";

function blankQuestion(): ExamQuestionPayload {
  return { questionText: "", options: ["", ""], correctOptionIndex: 0 };
}

// UI for an instructor to create/edit a MIDTERM/FINAL exam - quite different from QuizBuilder in that it
// adds settings for the time limit, passing score, attempt count, and number of questions drawn per attempt (must be less than the total question count).
// examUuid != null -> reload the ENTIRE current data (including the correct answers) via examApi.getForEdit
// before allowing edits, exactly like how QuizBuilder reloads an existing quiz - never starts from a blank form.
export function ExamBuilder({
  courseUuid,
  type,
  examUuid,
  onSaved,
  onClose,
}: {
  courseUuid: string;
  type: ExamType;
  examUuid: string | null;
  onSaved: () => void;
  onClose: () => void;
}) {
  const [title, setTitle] = useState(type === "MIDTERM" ? "Midterm Exam" : "Final Exam");
  const [timeLimitMinutes, setTimeLimitMinutes] = useState("30");
  const [passingScorePercent, setPassingScorePercent] = useState("70");
  const [maxAttempts, setMaxAttempts] = useState("2");
  const [questionsPerAttempt, setQuestionsPerAttempt] = useState("5");
  const [questions, setQuestions] = useState<ExamQuestionPayload[]>([blankQuestion(), blankQuestion()]);
  const [isLoading, setIsLoading] = useState(!!examUuid);
  const [isSaving, setIsSaving] = useState(false);

  useEffect(() => {
    if (!examUuid) return;
    let cancelled = false;
    examApi
      .getForEdit(examUuid)
      .then((detail) => {
        if (cancelled) return;
        setTitle(detail.title);
        setTimeLimitMinutes(String(detail.timeLimitMinutes));
        setPassingScorePercent(String(detail.passingScorePercent));
        setMaxAttempts(String(detail.maxAttempts));
        setQuestionsPerAttempt(String(detail.questionsPerAttempt));
        setQuestions(
          detail.questions.map((q) => ({
            questionText: q.questionText,
            options: q.options,
            correctOptionIndex: q.correctOptionIndex,
          }))
        );
      })
      .catch((err) => toast.error(apiErrorMessage(err, "Could not load exam")))
      .finally(() => !cancelled && setIsLoading(false));
    return () => {
      cancelled = true;
    };
  }, [examUuid]);

  function updateQuestion(idx: number, patch: Partial<ExamQuestionPayload>) {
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
    setQuestions((prev) => (prev.length > 2 ? prev.filter((_, i) => i !== idx) : prev));
  }

  const questionsPerAttemptNum = Number(questionsPerAttempt) || 0;
  const bankTooSmall = questionsPerAttemptNum > questions.length;

  async function handleSave() {
    setIsSaving(true);
    try {
      await examApi.createOrUpdate(courseUuid, {
        type,
        title,
        timeLimitMinutes: Number(timeLimitMinutes),
        passingScorePercent: Number(passingScorePercent),
        maxAttempts: Number(maxAttempts),
        questionsPerAttempt: questionsPerAttemptNum,
        questions,
      });
      toast.success(`${type === "MIDTERM" ? "Midterm" : "Final"} exam saved`);
      onSaved();
    } catch (err) {
      toast.error(apiErrorMessage(err, "Could not save exam"));
    } finally {
      setIsSaving(false);
    }
  }

  const disabled =
    isSaving ||
    !title.trim() ||
    bankTooSmall ||
    questions.some((q) => !q.questionText.trim() || q.options.some((o) => !o.trim()));

  if (isLoading) {
    return <div className="rounded-lg border border-border p-4 text-sm text-muted-foreground">Loading exam...</div>;
  }

  return (
    <div className="flex flex-col gap-4 rounded-lg border border-border bg-muted/40 p-4">
      <div className="flex items-center justify-between">
        <Label>{type === "MIDTERM" ? "Midterm exam" : "Final exam"}</Label>
        <button onClick={onClose} className="rounded-md p-1 text-muted-foreground hover:bg-muted" aria-label="Close exam editor">
          <X className="size-4" />
        </button>
      </div>

      <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
        <div className="col-span-2 sm:col-span-4">
          <Label>Title</Label>
          <Input value={title} onChange={(e) => setTitle(e.target.value)} placeholder="e.g. Final Exam" />
        </div>
        <div>
          <Label>Time limit (min)</Label>
          <Input type="number" min={1} value={timeLimitMinutes} onChange={(e) => setTimeLimitMinutes(e.target.value)} />
        </div>
        <div>
          <Label>Passing score (%)</Label>
          <Input type="number" min={1} max={100} value={passingScorePercent} onChange={(e) => setPassingScorePercent(e.target.value)} />
        </div>
        <div>
          <Label>Max attempts</Label>
          <Input type="number" min={1} value={maxAttempts} onChange={(e) => setMaxAttempts(e.target.value)} />
        </div>
        <div>
          <Label>Questions per attempt</Label>
          <Input type="number" min={1} value={questionsPerAttempt} onChange={(e) => setQuestionsPerAttempt(e.target.value)} />
        </div>
      </div>
      {bankTooSmall && (
        <p className="text-xs text-destructive">
          The question bank below must have more questions than &quot;Questions per attempt&quot; ({questionsPerAttemptNum}) so each attempt can draw a different set.
        </p>
      )}

      <p className="text-xs text-muted-foreground">
        Question bank ({questions.length} question{questions.length === 1 ? "" : "s"}) — each attempt randomly draws{" "}
        {questionsPerAttemptNum || "?"} of them, in a shuffled answer order.
      </p>

      {questions.map((q, qIdx) => (
        <div key={qIdx} className="flex flex-col gap-2.5 rounded-lg border border-border bg-card p-3.5">
          <div className="flex items-center justify-between">
            <Label>Question {qIdx + 1}</Label>
            {questions.length > 2 && (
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
                  name={`exam-correct-${qIdx}`}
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
        </div>
      ))}

      <Button type="button" variant="outline" onClick={addQuestion} className="self-start">
        <Plus className="size-4" /> Add question to bank
      </Button>

      <Button onClick={handleSave} disabled={disabled} className="self-start">
        {isSaving ? "Saving..." : "Save exam"}
      </Button>
    </div>
  );
}
