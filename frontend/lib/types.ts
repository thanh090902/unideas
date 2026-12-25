export type ApiResponse<T> = {
  code: number;
  result: T;
  message: string;
  path: string;
  traceId: string;
  timestamp: number;
};

export type PageResponse<T> = {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
};

export type UserRole = "ADMIN" | "INSTRUCTOR" | "STUDENT";
export type CourseStatus = "DRAFT" | "PUBLISHED" | "ARCHIVED";
export type UploadStatus = "PENDING" | "READY" | "FAILED";
export type OrderStatus = "PENDING" | "PAID" | "FAILED" | "CANCELLED" | "REFUNDED";
export type PaymentStatus = "INITIATED" | "SUCCEEDED" | "FAILED" | "REFUNDED";

export type UserResponse = {
  uuid: string;
  email: string;
  username: string;
  fullName: string;
  avatarUrl: string | null;
  role: UserRole;
  suspended: boolean;
  active: boolean;
  createdAt: string;
  lastLoginAt: string | null;
};

export type AuthResponse = {
  accessToken: string;
  refreshToken: string;
};

export type WalletStatusResponse = {
  address: string | null;
  verified: boolean;
};

export type WalletNonceResponse = {
  message: string;
};

export type CertificateStatus = "PENDING_WALLET" | "PENDING_MINT" | "MINTED" | "FAILED";

export type CertificateSummaryResponse = {
  uuid: string;
  courseTitle: string;
  status: CertificateStatus;
  tokenId: number | null;
  contractAddress: string | null;
  chainId: number | null;
  txHash: string | null;
  metadataUri: string | null;
  mintedAt: string | null;
};

export type CertificateVerifyItemResponse = {
  courseTitle: string;
  studentName: string;
  tokenId: number;
  contractAddress: string;
  chainId: number;
  txHash: string;
  blockExplorerUrl: string;
  mintedAt: string;
};

export type CategoryResponse = {
  id: number;
  name: string;
};

export type CourseSummaryResponse = {
  uuid: string;
  title: string;
  slug: string;
  thumbnailUrl: string | null;
  categoryName: string | null;
  instructorUuid: string;
  instructorName: string;
  status: CourseStatus;
  price: number;
  currency: string;
  isFree: boolean;
};

export type CourseVideoResponse = {
  id: number;
  title: string;
  durationSeconds: number | null;
  orderIndex: number;
  uploadStatus: UploadStatus;
  playbackUrl: string | null;
  // Only populated by the backend when the caller is an enrolled student - used to block seeking (Module 08).
  watchedSeconds?: number;
  firstPassCompleted?: boolean;
  // Watched >=90% of the duration (per the server) - used to show a checkmark, the threshold is never recomputed on the frontend.
  completed?: boolean;
  // true = an earlier video has an unfinished quiz - that quiz must be completed before this video can be watched.
  locked?: boolean;
};

export type QuizQuestionResponse = {
  id: number;
  questionText: string;
  options: string[];
  orderIndex: number;
};

export type QuizResponse = {
  id: number;
  title: string;
  questions: QuizQuestionResponse[];
};

export type QuizAnswerResultResponse = {
  questionId: number;
  selectedOptionIndex: number;
  correctOptionIndex: number;
  correct: boolean;
};

export type QuizAttemptResultResponse = {
  scorePercent: number;
  completedAt: string;
  answers: QuizAnswerResultResponse[];
};

export type CourseDetailResponse = {
  uuid: string;
  title: string;
  slug: string;
  description: string | null;
  thumbnailUrl: string | null;
  categoryName: string | null;
  instructorUuid: string;
  instructorName: string;
  status: CourseStatus;
  price: number;
  currency: string;
  isFree: boolean;
  completionThresholdPercent: number;
  // false = the instructor has disabled "must watch fully + no seeking" for this course (see Module 08).
  strictProgressEnabled: boolean;
  videos: CourseVideoResponse[];
  createdAt: string;
  updatedAt: string;
};

export type VideoPresignResponse = {
  videoId: number;
  s3PresignedPutUrl: string;
};

export type ThumbnailPresignResponse = {
  s3PresignedPutUrl: string;
};

export type EnrollmentResponse = {
  courseUuid: string;
  courseTitle: string;
  enrolledAt: string;
  progressPercent: number;
  completedAt: string | null;
};

export type CartItemResponse = {
  courseId: string;
  courseTitle: string;
  thumbnailUrl: string | null;
  unitPrice: number;
};

export type CartResponse = {
  items: CartItemResponse[];
  totalAmount: number;
  currency: string;
};

export type OrderCheckoutResponse = {
  orderId: string;
  checkoutUrl: string;
};

export type OrderItemResponse = {
  courseTitle: string;
  unitPrice: number;
};

export type OrderSummaryResponse = {
  orderId: string;
  status: OrderStatus;
  totalAmount: number;
  currency: string;
  createdAt: string;
  paidAt: string | null;
};

export type OrderDetailResponse = {
  orderId: string;
  status: OrderStatus;
  totalAmount: number;
  currency: string;
  items: OrderItemResponse[];
  createdAt: string;
  paidAt: string | null;
};

export type PaymentResponse = {
  providerPaymentIntentId: string | null;
  amount: number;
  currency: string;
  status: PaymentStatus;
  createdAt: string;
};

export type ExamType = "MIDTERM" | "FINAL";
export type ExamAttemptStatus = "IN_PROGRESS" | "SUBMITTED" | "AUTO_SUBMITTED" | "VOIDED";
export type ProctorEventType = "TAB_HIDDEN" | "FULLSCREEN_EXIT" | "COPY_ATTEMPT" | "PASTE_ATTEMPT";

export type ExamResponse = {
  uuid: string;
  type: ExamType;
  title: string;
  timeLimitMinutes: number;
  passingScorePercent: number;
  maxAttempts: number;
  questionsPerAttempt: number;
  questionBankSize: number;
};

export type ExamListItemResponse = {
  exam: ExamResponse;
  attemptsUsed: number;
  attemptsRemaining: number;
  bestScorePercent: number | null;
  passed: boolean;
};

export type ExamQuestionBankItemResponse = {
  questionText: string;
  options: string[];
  correctOptionIndex: number;
};

export type ExamDetailResponse = {
  uuid: string;
  type: ExamType;
  title: string;
  timeLimitMinutes: number;
  passingScorePercent: number;
  maxAttempts: number;
  questionsPerAttempt: number;
  questions: ExamQuestionBankItemResponse[];
};

export type ExamQuestionViewResponse = {
  attemptQuestionId: number;
  questionText: string;
  options: string[];
};

export type ExamStartResponse = {
  attemptUuid: string;
  expiresAt: string;
  currentQuestion: ExamQuestionViewResponse;
  questionNumber: number;
  totalQuestions: number;
};

export type ExamAnswerResultResponse = {
  finished: boolean;
  nextQuestion: ExamQuestionViewResponse | null;
  questionNumber: number;
  totalQuestions: number;
};

export type ExamSubmitResultResponse = {
  scorePercent: number;
  passed: boolean;
  correctCount: number;
  totalCount: number;
  submittedAt: string;
};

export type ExamAttemptSummaryResponse = {
  studentUsername: string;
  studentFullName: string;
  status: ExamAttemptStatus;
  scorePercent: number | null;
  passed: boolean | null;
  tabHiddenCount: number;
  fullscreenExitCount: number;
  submittedAt: string | null;
};

export type PostStatus = "PENDING" | "APPROVED" | "REJECTED";
export type ModerationDecision = "APPROVE" | "REJECT";
export type ReactionType = "LIKE" | "LOVE" | "HAHA" | "WOW" | "SAD" | "ANGRY";

export type ReactionSummaryResponse = {
  totalCount: number;
  countsByType: Partial<Record<ReactionType, number>>;
  myReaction: ReactionType | null;
};

export type PostResponse = {
  uuid: string;
  courseUuid: string;
  authorUuid: string;
  authorName: string;
  content: string;
  status: PostStatus;
  isUrgent: boolean;
  createdAt: string;
  isInstructorAuthor: boolean;
  isAdminAuthor: boolean;
  reactionSummary: ReactionSummaryResponse;
  imageUrl: string | null;
  commentCount: number;
};

export type CommentResponse = {
  uuid: string;
  authorUuid: string;
  authorName: string;
  content: string;
  createdAt: string;
  isInstructorAuthor: boolean;
  isAdminAuthor: boolean;
  reactionSummary: ReactionSummaryResponse;
  parentCommentUuid: string | null;
  imageUrl: string | null;
};

export type AttachmentPresignResponse = {
  key: string;
  uploadUrl: string;
};

export type UrgencyQueueItemResponse = {
  uuid: string;
  courseUuid: string;
  courseTitle: string;
  postUuid: string;
  postContent: string;
  authorName: string;
  notifiedInstructorAt: string;
  slaMinutes: number;
  acknowledgedAt: string | null;
  acknowledgedByName: string | null;
};

export type UrgentAlertMessage = {
  escalationUuid: string;
  courseUuid: string;
  courseTitle: string;
  postContentPreview: string;
};

export type DiscussionEventMessage = {
  type: "POST_CREATED" | "POST_MODERATED" | "COMMENT_CREATED";
  postUuid: string;
  commentUuid: string | null;
};

export type NotificationType = "NEW_POST" | "NEW_COMMENT" | "POST_FLAGGED" | "CHEER";

export type NotificationResponse = {
  uuid: string;
  type: NotificationType;
  isUrgent: boolean;
  previewText: string;
  courseUuid: string;
  courseTitle: string;
  postUuid: string | null; // null for a notification not tied to a specific post (e.g. CHEER)
  triggeredByName: string;
  createdAt: string;
  readAt: string | null;
};

export type UnreadCountResponse = {
  count: number;
};

export type NotificationEventMessage = {
  notificationUuid: string;
  type: NotificationType;
  isUrgent: boolean;
  previewText: string;
  courseUuid: string;
  courseTitle: string;
  postUuid: string | null;
};

export type RatingResponse = {
  uuid: string;
  studentName: string;
  rating: number;
  comment: string | null;
  createdAt: string;
  updatedAt: string;
};

export type RatingSummaryResponse = {
  average: number;
  count: number;
  distribution: Partial<Record<1 | 2 | 3 | 4 | 5, number>>;
};

export type CourseStatsResponse = {
  courseUuid: string;
  title: string;
  instructorName: string;
  memberCount: number;
  postCount: number;
  avgRating: number;
  ratingCount: number;
  createdAt: string;
};

export type AdminOverviewResponse = {
  totalCourses: number;
  totalStudents: number;
  totalInstructors: number;
  totalPosts: number;
  totalRatings: number;
  platformAvgRating: number;
  topByMembers: CourseStatsResponse[];
  topByPosts: CourseStatsResponse[];
  topRated: CourseStatsResponse[];
};

export type ApiError = {
  code: number;
  message: string;
  path?: string;
  timestamp?: number;
};
