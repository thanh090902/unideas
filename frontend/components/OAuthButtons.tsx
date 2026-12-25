import { API_BASE_URL } from "@/lib/axiosClient";
import { buttonVariants } from "@/components/ui/button";
import { cn } from "@/lib/utils";

// A direct navigation (not via axios) - the backend will 302 to the provider's login page, then come
// back to the backend itself at /auth/oauth2/{provider}/callback, and only then redirect back to the frontend with a
// one-time exchange code (see OAuth2Controller/app/auth/callback). This must be a real browser
// navigation, not a fetch/XHR.
export function OAuthButtons() {
  return (
    <div className="flex flex-col gap-2.5">
      <a
        href={`${API_BASE_URL}/auth/oauth2/github/start`}
        className={cn(buttonVariants({ variant: "outline", size: "lg" }))}
      >
        <GithubMark className="size-4" /> Continue with GitHub
      </a>
      <a
        href={`${API_BASE_URL}/auth/oauth2/google/start`}
        className={cn(buttonVariants({ variant: "outline", size: "lg" }))}
      >
        <GoogleMark className="size-4" /> Continue with Google
      </a>
    </div>
  );
}

function GithubMark({ className }: { className?: string }) {
  return (
    <svg viewBox="0 0 24 24" className={className} fill="currentColor" aria-hidden="true">
      <path d="M12 .5C5.73.5.5 5.73.5 12c0 5.08 3.29 9.39 7.86 10.91.57.1.78-.25.78-.55 0-.27-.01-1.17-.02-2.12-3.2.7-3.88-1.36-3.88-1.36-.52-1.33-1.28-1.68-1.28-1.68-1.04-.71.08-.7.08-.7 1.15.08 1.76 1.18 1.76 1.18 1.03 1.76 2.7 1.25 3.36.96.1-.75.4-1.25.73-1.54-2.55-.29-5.24-1.28-5.24-5.69 0-1.26.45-2.29 1.18-3.09-.12-.29-.51-1.46.11-3.05 0 0 .97-.31 3.18 1.18a11 11 0 0 1 5.79 0c2.21-1.49 3.18-1.18 3.18-1.18.62 1.59.23 2.76.11 3.05.74.8 1.18 1.83 1.18 3.09 0 4.42-2.69 5.39-5.25 5.68.41.36.78 1.07.78 2.16 0 1.56-.01 2.82-.01 3.2 0 .3.21.66.79.55A10.52 10.52 0 0 0 23.5 12C23.5 5.73 18.27.5 12 .5Z" />
    </svg>
  );
}

function GoogleMark({ className }: { className?: string }) {
  return (
    <svg viewBox="0 0 24 24" className={className} aria-hidden="true">
      <path
        fill="#4285F4"
        d="M23.52 12.27c0-.85-.07-1.47-.22-2.12H12v3.85h6.62c-.13 1.1-.86 2.76-2.47 3.88l-.02.15 3.59 2.78.25.02c2.28-2.1 3.55-5.2 3.55-8.56Z"
      />
      <path
        fill="#34A853"
        d="M12 24c3.24 0 5.95-1.07 7.94-2.9l-3.78-2.93c-1.01.7-2.37 1.19-4.16 1.19-3.17 0-5.86-2.09-6.82-4.98l-.14.01-3.73 2.89-.05.13C3.23 21.3 7.27 24 12 24Z"
      />
      <path
        fill="#FBBC05"
        d="M5.18 14.38A7.4 7.4 0 0 1 4.78 12c0-.83.15-1.63.39-2.38l-.01-.16-3.78-2.94-.12.06A11.98 11.98 0 0 0 0 12c0 1.93.47 3.76 1.3 5.38Z"
      />
      <path
        fill="#EA4335"
        d="M12 4.75c2.26 0 3.78.97 4.65 1.79l3.39-3.3C17.94 1.19 15.24 0 12 0 7.27 0 3.23 2.7 1.26 6.62l3.91 3.04C6.14 6.84 8.83 4.75 12 4.75Z"
      />
    </svg>
  );
}
