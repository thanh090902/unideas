"use client";

import { useEffect, useRef, useState } from "react";
import toast from "react-hot-toast";
import { AlertTriangle, Check, Image as ImageIcon, MessageCircle, Send, X } from "lucide-react";
import { coursePostApi, postCommentApi } from "@/lib/api/discussion";
import { videosApi } from "@/lib/api/videos";
import { apiErrorMessage } from "@/lib/axiosClient";
import { Button } from "@/components/ui/button";
import { Textarea } from "@/components/ui/textarea";
import { Skeleton } from "@/components/ui/skeleton";
import { AdminBadge, InstructorBadge, PostStatusBadge } from "@/components/StatusBadge";
import { ReactionBar } from "@/components/discussion/ReactionBar";
import { connectDiscussionEvents } from "@/lib/ws";
import type { CommentResponse, DiscussionEventMessage, PostResponse, ReactionSummaryResponse } from "@/lib/types";

// Shared by both the post and comment composer - presign then PUT straight to S3 (reusing
// videosApi.uploadToPresignedUrl), returning the key to send along with the content in the create post/comment request
// (see CoursePostController.presignAttachment on the backend; the entity doesn't exist yet at presign time).
async function uploadAttachment(file: File): Promise<string> {
  const { key, uploadUrl } = await coursePostApi.presignAttachment(file.type);
  await videosApi.uploadToPresignedUrl(uploadUrl, file);
  return key;
}

function ImagePicker({
  file,
  onPick,
  onClear,
  disabled,
}: {
  file: File | null;
  onPick: (file: File) => void;
  onClear: () => void;
  disabled?: boolean;
}) {
  const inputRef = useRef<HTMLInputElement>(null);
  const [previewUrl, setPreviewUrl] = useState<string | null>(null);

  useEffect(() => {
    if (!file) {
      setPreviewUrl(null);
      return;
    }
    const url = URL.createObjectURL(file);
    setPreviewUrl(url);
    return () => URL.revokeObjectURL(url);
  }, [file]);

  return (
    <div className="flex items-center gap-2">
      <input
        ref={inputRef}
        type="file"
        accept="image/*"
        className="hidden"
        onChange={(e) => {
          const picked = e.target.files?.[0];
          if (picked) onPick(picked);
          e.target.value = "";
        }}
      />
      <Button
        type="button"
        variant="ghost"
        size="sm"
        disabled={disabled}
        onClick={() => inputRef.current?.click()}
        className="h-7 px-2 text-muted-foreground"
      >
        <ImageIcon className="size-3.5" /> {file ? "Change image" : "Add image"}
      </Button>
      {previewUrl && (
        <div className="relative">
          <img src={previewUrl} alt="" className="h-10 w-10 rounded-md object-cover" />
          <button
            type="button"
            onClick={onClear}
            className="absolute -right-1.5 -top-1.5 rounded-full bg-destructive p-0.5 text-destructive-foreground"
          >
            <X className="size-2.5" />
          </button>
        </div>
      )}
    </div>
  );
}

// Discussion panel attached to a course - shared by students (sees only APPROVED posts) and
// instructors/admins (sees everything + a re-moderate button, see CoursePostServiceImpl.list()/moderate() on the backend).
// The AI moderation result is available right when a post is created (a synchronous call), there's no "waiting for AI" state.
// Realtime over WebSocket is only a "something new happened, re-fetch via REST" signal (same as UrgencyDashboardPage),
// it never merges data from the WS payload itself - REST is always the single source of truth.
export function DiscussionPanel({ courseUuid, canModerate }: { courseUuid: string; canModerate: boolean }) {
  const [posts, setPosts] = useState<PostResponse[] | null>(null);
  const [newContent, setNewContent] = useState("");
  const [newImage, setNewImage] = useState<File | null>(null);
  const [isPosting, setIsPosting] = useState(false);
  const [moderatingUuid, setModeratingUuid] = useState<string | null>(null);
  const [openCommentsFor, setOpenCommentsFor] = useState<string | null>(null);
  const [commentRefreshSignal, setCommentRefreshSignal] = useState<Record<string, number>>({});

  useEffect(() => {
    load();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [courseUuid]);

  useEffect(() => {
    const disconnect = connectDiscussionEvents(courseUuid, (event: DiscussionEventMessage) => {
      if (event.type === "COMMENT_CREATED") {
        setCommentRefreshSignal((prev) => ({ ...prev, [event.postUuid]: (prev[event.postUuid] ?? 0) + 1 }));
        setPosts((prev) =>
          prev?.map((p) => (p.uuid === event.postUuid ? { ...p, commentCount: p.commentCount + 1 } : p)) ?? null
        );
      } else {
        load();
      }
    });
    return disconnect;
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [courseUuid]);

  function load() {
    coursePostApi
      .list(courseUuid)
      .then(setPosts)
      .catch((err) => toast.error(apiErrorMessage(err, "Could not load discussion")));
  }

  async function handleCreate(e: React.FormEvent) {
    e.preventDefault();
    if (!newContent.trim()) return;
    setIsPosting(true);
    try {
      const imageKey = newImage ? await uploadAttachment(newImage) : null;
      const post = await coursePostApi.create(courseUuid, newContent.trim(), imageKey);
      setNewContent("");
      setNewImage(null);
      if (post.status === "REJECTED") {
        toast.error("Your post was flagged by moderation and hidden from other students.");
      } else if (post.isUrgent) {
        toast.success("Posted. This looks urgent — the instructor has been notified.");
      } else {
        toast.success("Posted");
      }
      load();
    } catch (err) {
      toast.error(apiErrorMessage(err, "Could not create post"));
    } finally {
      setIsPosting(false);
    }
  }

  function handlePostReactionChange(postUuid: string, summary: ReactionSummaryResponse) {
    setPosts((prev) => prev?.map((p) => (p.uuid === postUuid ? { ...p, reactionSummary: summary } : p)) ?? null);
  }

  async function handleModerate(postUuid: string, decision: "APPROVE" | "REJECT") {
    setModeratingUuid(postUuid);
    try {
      await coursePostApi.moderate(postUuid, decision);
      toast.success(decision === "APPROVE" ? "Post approved" : "Post rejected");
      load();
    } catch (err) {
      toast.error(apiErrorMessage(err, "Could not moderate post"));
    } finally {
      setModeratingUuid(null);
    }
  }

  if (posts === null) {
    return (
      <div className="flex flex-col gap-3">
        <Skeleton className="h-24 w-full" />
        <Skeleton className="h-24 w-full" />
      </div>
    );
  }

  return (
    <div className="flex flex-col gap-4">
      <form onSubmit={handleCreate} className="flex flex-col gap-2">
        <Textarea
          placeholder="Ask a question or share something with the class..."
          value={newContent}
          maxLength={5000}
          onChange={(e) => setNewContent(e.target.value)}
          disabled={isPosting}
        />
        <div className="flex items-center justify-between gap-2">
          <ImagePicker file={newImage} onPick={setNewImage} onClear={() => setNewImage(null)} disabled={isPosting} />
          <Button type="submit" size="sm" disabled={isPosting || !newContent.trim()}>
            <Send className="size-3.5" /> {isPosting ? "Posting..." : "Post"}
          </Button>
        </div>
      </form>

      {posts.length === 0 ? (
        <p className="text-sm text-muted-foreground">No posts yet — be the first to start a discussion.</p>
      ) : (
        <ul className="flex flex-col gap-3">
          {posts.map((post) => (
            <li key={post.uuid} className="rounded-lg border border-border p-4">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="flex items-center gap-2 text-sm">
                  <span className="font-medium">{post.authorName}</span>
                  {post.isInstructorAuthor && <InstructorBadge />}
                  {post.isAdminAuthor && <AdminBadge />}
                  <span className="text-xs text-muted-foreground">
                    {new Date(post.createdAt).toLocaleString()}
                  </span>
                </div>
                <div className="flex items-center gap-1.5">
                  {post.isUrgent && (
                    <span className="flex items-center gap-1 rounded-full bg-destructive/15 px-2.5 py-1 text-xs font-medium text-destructive">
                      <AlertTriangle className="size-3" /> Urgent
                    </span>
                  )}
                  {canModerate && <PostStatusBadge status={post.status} />}
                </div>
              </div>

              <p className="mt-2 whitespace-pre-wrap text-sm">{post.content}</p>
              {post.imageUrl && (
                <img src={post.imageUrl} alt="" className="mt-2 max-h-64 rounded-lg object-cover" />
              )}

              <div className="mt-3 flex items-center gap-3">
                <ReactionBar
                  target={{ kind: "post", uuid: post.uuid }}
                  summary={post.reactionSummary}
                  onChange={(summary) => handlePostReactionChange(post.uuid, summary)}
                />

                <button
                  type="button"
                  onClick={() => setOpenCommentsFor(openCommentsFor === post.uuid ? null : post.uuid)}
                  className="flex items-center gap-1.5 text-xs font-medium text-muted-foreground hover:text-foreground"
                >
                  <MessageCircle className="size-3.5" />
                  {openCommentsFor === post.uuid
                    ? "Hide comments"
                    : post.commentCount > 0
                      ? `Comments (${post.commentCount})`
                      : "Comments"}
                </button>

                {canModerate && post.status !== "APPROVED" && (
                  <Button
                    type="button"
                    variant="ghost"
                    size="sm"
                    disabled={moderatingUuid === post.uuid}
                    onClick={() => handleModerate(post.uuid, "APPROVE")}
                    className="h-7 px-2 text-success hover:text-success"
                  >
                    <Check className="size-3.5" /> Approve
                  </Button>
                )}
                {canModerate && post.status !== "REJECTED" && (
                  <Button
                    type="button"
                    variant="ghost"
                    size="sm"
                    disabled={moderatingUuid === post.uuid}
                    onClick={() => handleModerate(post.uuid, "REJECT")}
                    className="h-7 px-2 text-destructive hover:text-destructive"
                  >
                    <X className="size-3.5" /> Reject
                  </Button>
                )}
              </div>

              {openCommentsFor === post.uuid && (
                <CommentThread postUuid={post.uuid} refreshKey={commentRefreshSignal[post.uuid] ?? 0} />
              )}
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}

// Replies only go one level deep (real Facebook-style: replying-to-a-reply attaches to the same root
// comment, not creating a new nesting level - see PostCommentServiceImpl.create() on the backend, enforced server-side).
function CommentThread({ postUuid, refreshKey }: { postUuid: string; refreshKey: number }) {
  const [comments, setComments] = useState<CommentResponse[] | null>(null);
  const [newComment, setNewComment] = useState("");
  const [newCommentImage, setNewCommentImage] = useState<File | null>(null);
  const [isPosting, setIsPosting] = useState(false);
  const [replyingTo, setReplyingTo] = useState<{ topLevelUuid: string; authorName: string } | null>(null);

  useEffect(() => {
    postCommentApi
      .list(postUuid)
      .then(setComments)
      .catch((err) => toast.error(apiErrorMessage(err, "Could not load comments")));
    // refreshKey increments whenever a COMMENT_CREATED event arrives over WebSocket for this exact post -
    // it's only used as a trigger to re-fetch via REST, never to merge data from the WS payload itself (see DiscussionPanel).
  }, [postUuid, refreshKey]);

  function startReply(topLevelUuid: string, authorName: string) {
    setReplyingTo({ topLevelUuid, authorName });
    setNewComment(`@${authorName} `);
  }

  function cancelReply() {
    setReplyingTo(null);
    setNewComment("");
  }

  async function handleAddComment(e: React.FormEvent) {
    e.preventDefault();
    if (!newComment.trim()) return;
    setIsPosting(true);
    try {
      const imageKey = newCommentImage ? await uploadAttachment(newCommentImage) : null;
      const comment = await postCommentApi.create(postUuid, newComment.trim(), replyingTo?.topLevelUuid, imageKey);
      setComments((prev) => [...(prev ?? []), comment]);
      setNewCommentImage(null);
      cancelReply();
    } catch (err) {
      toast.error(apiErrorMessage(err, "Could not add comment"));
    } finally {
      setIsPosting(false);
    }
  }

  function handleCommentReactionChange(commentUuid: string, summary: ReactionSummaryResponse) {
    setComments((prev) => prev?.map((c) => (c.uuid === commentUuid ? { ...c, reactionSummary: summary } : c)) ?? null);
  }

  const topLevelComments = comments?.filter((c) => !c.parentCommentUuid) ?? [];
  const repliesByParent = new Map<string, CommentResponse[]>();
  comments?.forEach((c) => {
    if (!c.parentCommentUuid) return;
    repliesByParent.set(c.parentCommentUuid, [...(repliesByParent.get(c.parentCommentUuid) ?? []), c]);
  });

  return (
    <div className="mt-3 flex flex-col gap-2.5 border-t border-border pt-3">
      {comments === null ? (
        <Skeleton className="h-8 w-full" />
      ) : comments.length === 0 ? (
        <p className="text-xs text-muted-foreground">No comments yet.</p>
      ) : (
        <ul className="flex flex-col gap-2">
          {topLevelComments.map((c) => (
            <li key={c.uuid} className="flex flex-col gap-2">
              <CommentRow
                comment={c}
                onReactionChange={handleCommentReactionChange}
                onReply={() => startReply(c.uuid, c.authorName)}
              />
              {(repliesByParent.get(c.uuid) ?? []).length > 0 && (
                <ul className="ml-6 flex flex-col gap-2 border-l border-border pl-3">
                  {(repliesByParent.get(c.uuid) ?? []).map((r) => (
                    <li key={r.uuid}>
                      <CommentRow
                        comment={r}
                        onReactionChange={handleCommentReactionChange}
                        onReply={() => startReply(c.uuid, r.authorName)}
                      />
                    </li>
                  ))}
                </ul>
              )}
            </li>
          ))}
        </ul>
      )}
      <form onSubmit={handleAddComment} className="flex flex-col gap-1.5">
        {replyingTo && (
          <div className="flex items-center gap-2 text-xs text-muted-foreground">
            Replying to <span className="font-medium">{replyingTo.authorName}</span>
            <button type="button" onClick={cancelReply} className="text-primary hover:underline">
              Cancel
            </button>
          </div>
        )}
        <div className="flex items-center gap-2">
          <input
            value={newComment}
            maxLength={2000}
            onChange={(e) => setNewComment(e.target.value)}
            placeholder={replyingTo ? `Reply to ${replyingTo.authorName}...` : "Write a comment..."}
            disabled={isPosting}
            className="h-8 flex-1 rounded-md border border-input bg-card px-2.5 text-sm outline-none focus-visible:border-primary"
          />
          <Button type="submit" size="sm" variant="outline" disabled={isPosting || !newComment.trim()} className="h-8">
            {replyingTo ? "Reply" : "Comment"}
          </Button>
        </div>
        <ImagePicker
          file={newCommentImage}
          onPick={setNewCommentImage}
          onClear={() => setNewCommentImage(null)}
          disabled={isPosting}
        />
      </form>
    </div>
  );
}

function CommentRow({
  comment,
  onReactionChange,
  onReply,
}: {
  comment: CommentResponse;
  onReactionChange: (commentUuid: string, summary: ReactionSummaryResponse) => void;
  onReply: () => void;
}) {
  return (
    <div className="rounded-md bg-muted px-3 py-2 text-sm">
      <div className="flex items-center gap-2">
        <span className="font-medium">{comment.authorName}</span>
        {comment.isInstructorAuthor && <InstructorBadge />}
        {comment.isAdminAuthor && <AdminBadge />}
        <span className="text-xs text-muted-foreground">{new Date(comment.createdAt).toLocaleString()}</span>
      </div>
      <p className="mt-0.5 whitespace-pre-wrap">{comment.content}</p>
      {comment.imageUrl && (
        <img src={comment.imageUrl} alt="" className="mt-1.5 max-h-48 rounded-md object-cover" />
      )}
      <div className="mt-1.5 flex items-center gap-3">
        <ReactionBar
          target={{ kind: "comment", uuid: comment.uuid }}
          summary={comment.reactionSummary}
          onChange={(summary) => onReactionChange(comment.uuid, summary)}
        />
        <button type="button" onClick={onReply} className="text-xs font-medium text-muted-foreground hover:text-foreground">
          Reply
        </button>
      </div>
    </div>
  );
}
