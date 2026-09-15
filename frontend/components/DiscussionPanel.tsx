"use client";

import { useEffect, useState } from "react";
import toast from "react-hot-toast";
import { AlertTriangle, Check, MessageCircle, Send, X } from "lucide-react";
import { coursePostApi, postCommentApi } from "@/lib/api/discussion";
import { apiErrorMessage } from "@/lib/axiosClient";
import { Button } from "@/components/ui/button";
import { Textarea } from "@/components/ui/textarea";
import { Skeleton } from "@/components/ui/skeleton";
import { PostStatusBadge } from "@/components/StatusBadge";
import type { CommentResponse, PostResponse } from "@/lib/types";

// Khung thao luan gan vao 1 khoa hoc - dung chung cho hoc vien (chi thay bai APPROVED) va giang
// vien/admin (thay tat ca + nut duyet lai, xem CoursePostServiceImpl.list()/moderate() o backend).
// Ket qua kiem duyet AI co ngay khi tao bai (goi dong bo), khong co trang thai "dang cho AI".
export function DiscussionPanel({ courseUuid, canModerate }: { courseUuid: string; canModerate: boolean }) {
  const [posts, setPosts] = useState<PostResponse[] | null>(null);
  const [newContent, setNewContent] = useState("");
  const [isPosting, setIsPosting] = useState(false);
  const [moderatingUuid, setModeratingUuid] = useState<string | null>(null);
  const [openCommentsFor, setOpenCommentsFor] = useState<string | null>(null);

  useEffect(() => {
    load();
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
      const post = await coursePostApi.create(courseUuid, newContent.trim());
      setNewContent("");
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
        <Button type="submit" size="sm" disabled={isPosting || !newContent.trim()} className="self-end">
          <Send className="size-3.5" /> {isPosting ? "Posting..." : "Post"}
        </Button>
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

              <div className="mt-3 flex items-center gap-3">
                <button
                  type="button"
                  onClick={() => setOpenCommentsFor(openCommentsFor === post.uuid ? null : post.uuid)}
                  className="flex items-center gap-1.5 text-xs font-medium text-muted-foreground hover:text-foreground"
                >
                  <MessageCircle className="size-3.5" />
                  {openCommentsFor === post.uuid ? "Hide comments" : "Comments"}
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

              {openCommentsFor === post.uuid && <CommentThread postUuid={post.uuid} />}
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}

function CommentThread({ postUuid }: { postUuid: string }) {
  const [comments, setComments] = useState<CommentResponse[] | null>(null);
  const [newComment, setNewComment] = useState("");
  const [isPosting, setIsPosting] = useState(false);

  useEffect(() => {
    postCommentApi
      .list(postUuid)
      .then(setComments)
      .catch((err) => toast.error(apiErrorMessage(err, "Could not load comments")));
  }, [postUuid]);

  async function handleAddComment(e: React.FormEvent) {
    e.preventDefault();
    if (!newComment.trim()) return;
    setIsPosting(true);
    try {
      const comment = await postCommentApi.create(postUuid, newComment.trim());
      setComments((prev) => [...(prev ?? []), comment]);
      setNewComment("");
    } catch (err) {
      toast.error(apiErrorMessage(err, "Could not add comment"));
    } finally {
      setIsPosting(false);
    }
  }

  return (
    <div className="mt-3 flex flex-col gap-2.5 border-t border-border pt-3">
      {comments === null ? (
        <Skeleton className="h-8 w-full" />
      ) : comments.length === 0 ? (
        <p className="text-xs text-muted-foreground">No comments yet.</p>
      ) : (
        <ul className="flex flex-col gap-2">
          {comments.map((c) => (
            <li key={c.uuid} className="rounded-md bg-muted px-3 py-2 text-sm">
              <div className="flex items-center gap-2">
                <span className="font-medium">{c.authorName}</span>
                <span className="text-xs text-muted-foreground">{new Date(c.createdAt).toLocaleString()}</span>
              </div>
              <p className="mt-0.5 whitespace-pre-wrap">{c.content}</p>
            </li>
          ))}
        </ul>
      )}
      <form onSubmit={handleAddComment} className="flex items-center gap-2">
        <input
          value={newComment}
          maxLength={2000}
          onChange={(e) => setNewComment(e.target.value)}
          placeholder="Write a comment..."
          disabled={isPosting}
          className="h-8 flex-1 rounded-md border border-input bg-card px-2.5 text-sm outline-none focus-visible:border-primary"
        />
        <Button type="submit" size="sm" variant="outline" disabled={isPosting || !newComment.trim()} className="h-8">
          Reply
        </Button>
      </form>
    </div>
  );
}
