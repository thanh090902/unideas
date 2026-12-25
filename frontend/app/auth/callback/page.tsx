"use client";

import { Suspense, useEffect, useState } from "react";
import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { GraduationCap, Loader2, XCircle } from "lucide-react";
import toast from "react-hot-toast";
import { useAuth } from "@/components/AuthProvider";
import { apiErrorMessage } from "@/lib/axiosClient";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";

export default function OAuthCallbackPage() {
  return (
    <Suspense fallback={<CallbackSkeleton />}>
      <OAuthCallbackContent />
    </Suspense>
  );
}

function CallbackSkeleton() {
  return (
    <div className="flex min-h-[calc(100vh-4rem)] items-center justify-center px-4 py-16">
      <Skeleton className="h-64 w-full max-w-md" />
    </div>
  );
}

// The final destination of the GitHub/Google -> backend -> here redirect chain: the URL only carries a
// one-time exchange code (not a real JWT), this page just exchanges that code for the token pair via
// completeOAuthLogin (see AuthProvider.tsx / OAuth2ServiceImpl.exchange() on the backend).
function OAuthCallbackContent() {
  const searchParams = useSearchParams();
  const code = searchParams.get("code");
  const { completeOAuthLogin } = useAuth();
  const router = useRouter();
  const [errorMessage, setErrorMessage] = useState(code ? "" : "Missing login code");

  useEffect(() => {
    if (!code) return;
    completeOAuthLogin(code)
      .then(() => {
        toast.success("Signed in successfully");
        router.push("/");
      })
      .catch((err) => setErrorMessage(apiErrorMessage(err, "Could not complete login")));
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [code]);

  if (!errorMessage) {
    return (
      <div className="flex min-h-[calc(100vh-4rem)] items-center justify-center px-4 py-16">
        <Card className="w-full max-w-md">
          <CardHeader className="items-center text-center">
            <span className="mb-2 flex size-11 items-center justify-center rounded-xl bg-primary text-primary-foreground">
              <GraduationCap className="size-5.5" />
            </span>
            <CardTitle className="text-2xl">Signing you in...</CardTitle>
            <CardDescription>Just a moment</CardDescription>
          </CardHeader>
          <CardContent className="flex items-center justify-center">
            <Loader2 className="size-8 animate-spin text-muted-foreground" />
          </CardContent>
        </Card>
      </div>
    );
  }

  return (
    <div className="flex min-h-[calc(100vh-4rem)] items-center justify-center px-4 py-16">
      <Card className="w-full max-w-md">
        <CardHeader className="items-center text-center">
          <span className="mb-2 flex size-11 items-center justify-center rounded-xl bg-primary text-primary-foreground">
            <GraduationCap className="size-5.5" />
          </span>
          <CardTitle className="text-2xl">Sign-in failed</CardTitle>
        </CardHeader>
        <CardContent className="flex flex-col items-center gap-4 text-center">
          <XCircle className="size-8 text-destructive" />
          <p className="text-sm text-muted-foreground">{errorMessage}</p>
          <Link href="/login">
            <Button variant="outline">Back to login</Button>
          </Link>
        </CardContent>
      </Card>
    </div>
  );
}
