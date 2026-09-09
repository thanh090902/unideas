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
  createdAt: string;
  lastLoginAt: string | null;
};

export type AuthResponse = {
  accessToken: string;
  refreshToken: string;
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
  // Chi duoc backend dien khi nguoi goi la hoc vien da ghi danh - dung de chan tua toi (Module 08).
  watchedSeconds?: number;
  firstPassCompleted?: boolean;
  // Da xem >=90% thoi luong (theo server) - dung de hien dau tick, khong tinh lai nguong o frontend.
  completed?: boolean;
  // true = mot video truoc do co quiz chua lam - phai lam quiz do truoc khi xem duoc video nay.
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
  // false = giang vien tat "bat buoc xem het + khong tua" cho khoa nay (xem Module 08).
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

export type ApiError = {
  code: number;
  message: string;
  path?: string;
  timestamp?: number;
};
