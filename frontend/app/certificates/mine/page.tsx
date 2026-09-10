"use client";

import { useEffect, useState } from "react";
import toast from "react-hot-toast";
import { Award, ExternalLink, Clock, AlertTriangle } from "lucide-react";
import { certificatesApi } from "@/lib/api/certificates";
import { apiErrorMessage } from "@/lib/axiosClient";
import { useRequireRole } from "@/hooks/useRequireRole";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import type { CertificateSummaryResponse } from "@/lib/types";

const statusCopy: Record<CertificateSummaryResponse["status"], { label: string; hint: string }> = {
  PENDING_WALLET: { label: "Waiting for wallet", hint: "Link a MetaMask wallet in your Profile to receive this certificate." },
  PENDING_MINT: { label: "Minting...", hint: "Your certificate is being issued on-chain, this can take a moment." },
  MINTED: { label: "Issued", hint: "" },
  FAILED: { label: "Failed", hint: "Something went wrong while minting - contact support." },
};

export default function MyCertificatesPage() {
  const { ready } = useRequireRole(["STUDENT"]);
  const [certificates, setCertificates] = useState<CertificateSummaryResponse[] | null>(null);

  useEffect(() => {
    if (!ready) return;
    certificatesApi
      .mine()
      .then(setCertificates)
      .catch((err) => toast.error(apiErrorMessage(err, "Could not load certificates")));
  }, [ready]);

  if (!ready || certificates === null) {
    return (
      <div className="mx-auto max-w-2xl px-4 py-10 sm:px-6">
        <Skeleton className="mb-6 h-8 w-1/2" />
        <Skeleton className="h-40 w-full" />
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-2xl px-4 py-10 sm:px-6">
      <h1 className="mb-6 flex items-center gap-2 font-display text-xl font-bold">
        <Award className="size-5" /> My Certificates
      </h1>

      {certificates.length === 0 ? (
        <p className="text-sm text-muted-foreground">
          Complete a course to earn your first non-transferable certificate NFT.
        </p>
      ) : (
        <div className="flex flex-col gap-4">
          {certificates.map((cert) => {
            const copy = statusCopy[cert.status];
            return (
              <Card key={cert.uuid}>
                <CardHeader>
                  <CardTitle className="flex items-center justify-between text-base">
                    <span>{cert.courseTitle}</span>
                    <span
                      className={
                        cert.status === "MINTED"
                          ? "text-xs font-medium text-success"
                          : cert.status === "FAILED"
                            ? "text-xs font-medium text-destructive"
                            : "text-xs font-medium text-muted-foreground"
                      }
                    >
                      {copy.label}
                    </span>
                  </CardTitle>
                </CardHeader>
                <CardContent className="flex flex-col gap-2 text-sm">
                  {cert.status === "MINTED" ? (
                    <>
                      <p>
                        <span className="text-muted-foreground">Token ID:</span> #{cert.tokenId}
                      </p>
                      <a
                        href={`https://amoy.polygonscan.com/tx/${cert.txHash}`}
                        target="_blank"
                        rel="noopener noreferrer"
                        className="inline-flex items-center gap-1.5 font-medium text-primary hover:underline"
                      >
                        View on block explorer <ExternalLink className="size-3.5" />
                      </a>
                    </>
                  ) : (
                    <p className="flex items-center gap-1.5 text-muted-foreground">
                      {cert.status === "FAILED" ? (
                        <AlertTriangle className="size-3.5 shrink-0" />
                      ) : (
                        <Clock className="size-3.5 shrink-0" />
                      )}
                      {copy.hint}
                    </p>
                  )}
                </CardContent>
              </Card>
            );
          })}
        </div>
      )}
    </div>
  );
}
