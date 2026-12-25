"use client";

import { Suspense, useEffect, useState } from "react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { CheckCircle2, GraduationCap, Loader2, XCircle } from "lucide-react";
import { authApi } from "@/lib/api/auth";
import { apiErrorMessage } from "@/lib/axiosClient";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";

export default function VerifyEmailPage() {
  return (
    <Suspense fallback={<VerifyEmailSkeleton />}>
      <VerifyEmailContent />
    </Suspense>
  );
}

function VerifyEmailSkeleton() {
  return (
    <div className="flex min-h-[calc(100vh-4rem)] items-center justify-center px-4 py-16">
      <Skeleton className="h-64 w-full max-w-md" />
    </div>
  );
}

// Registering with a password locks the account (active=false) until the link in the email containing
// this token is clicked - this page does exactly one thing: exchange the token for the server to activate it (see
// AuthenticationServiceImpl.verifyEmail()), it never logs the user in automatically (the user still needs /login).
function VerifyEmailContent() {
  const searchParams = useSearchParams();
  const token = searchParams.get("token");
  const [status, setStatus] = useState<"verifying" | "success" | "error">(token ? "verifying" : "error");
  const [errorMessage, setErrorMessage] = useState(token ? "" : "Missing verification token");

  useEffect(() => {
    if (!token) return;
    authApi
      .verifyEmail(token)
      .then(() => setStatus("success"))
      .catch((err) => {
        setStatus("error");
        setErrorMessage(apiErrorMessage(err, "This verification link is invalid or has expired"));
      });
  }, [token]);

  return (
    <div className="flex min-h-[calc(100vh-4rem)] items-center justify-center px-4 py-16">
      <Card className="w-full max-w-md">
        <CardHeader className="items-center text-center">
          <span className="mb-2 flex size-11 items-center justify-center rounded-xl bg-primary text-primary-foreground">
            <GraduationCap className="size-5.5" />
          </span>
          <CardTitle className="text-2xl">Account activation</CardTitle>
          <CardDescription>
            {status === "verifying" && "Activating your account..."}
            {status === "success" && "Your account is now active"}
            {status === "error" && "We could not activate your account"}
          </CardDescription>
        </CardHeader>
        <CardContent className="flex flex-col items-center gap-4 text-center">
          {status === "verifying" && <Loader2 className="size-8 animate-spin text-muted-foreground" />}
          {status === "success" && (
            <>
              <CheckCircle2 className="size-8 text-success" />
              <Link href="/login">
                <Button size="lg">Go to login</Button>
              </Link>
            </>
          )}
          {status === "error" && (
            <>
              <XCircle className="size-8 text-destructive" />
              <p className="text-sm text-muted-foreground">{errorMessage}</p>
              <Link href="/login">
                <Button variant="outline">Back to login</Button>
              </Link>
            </>
          )}
        </CardContent>
      </Card>
    </div>
  );
}
