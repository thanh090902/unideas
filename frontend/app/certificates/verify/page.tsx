"use client";

import { Suspense, useEffect, useState } from "react";
import { useSearchParams, useRouter } from "next/navigation";
import QRCode from "qrcode";
import toast from "react-hot-toast";
import { ShieldCheck, ExternalLink, Search } from "lucide-react";
import { certificatesApi } from "@/lib/api/certificates";
import { apiErrorMessage } from "@/lib/axiosClient";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import type { CertificateVerifyItemResponse } from "@/lib/types";

// A public page - does NOT require login, looks up certificates by wallet address (see
// CertificateController.verify). Anyone with this link or who scans the QR code can view it, in keeping
// with the NFT module's spirit of "publicly verifiable on-chain, no need to trust an intermediary authority".
export default function VerifyCertificatePage() {
  return (
    <Suspense fallback={<div className="mx-auto max-w-2xl px-4 py-16"><Skeleton className="h-64 w-full" /></div>}>
      <VerifyCertificateContent />
    </Suspense>
  );
}

function VerifyCertificateContent() {
  const searchParams = useSearchParams();
  const router = useRouter();
  const walletFromUrl = searchParams.get("wallet") ?? "";

  const [walletInput, setWalletInput] = useState(walletFromUrl);
  const [certificates, setCertificates] = useState<CertificateVerifyItemResponse[] | null>(null);
  const [isLoading, setIsLoading] = useState(false);
  const [hasSearched, setHasSearched] = useState(false);
  const [qrDataUrl, setQrDataUrl] = useState<string | null>(null);

  async function runVerify(wallet: string) {
    if (!wallet.trim()) return;
    setIsLoading(true);
    setHasSearched(true);
    try {
      const result = await certificatesApi.verify(wallet.trim());
      setCertificates(result);
    } catch (err) {
      toast.error(apiErrorMessage(err, "Could not verify certificates"));
      setCertificates([]);
    } finally {
      setIsLoading(false);
    }
  }

  useEffect(() => {
    if (walletFromUrl) {
      runVerify(walletFromUrl);
      const shareUrl = `${window.location.origin}/certificates/verify?wallet=${walletFromUrl}`;
      QRCode.toDataURL(shareUrl, { margin: 1, width: 160 }).then(setQrDataUrl).catch(() => {});
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [walletFromUrl]);

  function handleSearch(e: React.FormEvent) {
    e.preventDefault();
    router.push(`/certificates/verify?wallet=${walletInput.trim()}`);
  }

  return (
    <div className="mx-auto max-w-2xl px-4 py-10 sm:px-6">
      <div className="mb-6 flex items-center gap-2.5">
        <ShieldCheck className="size-6 text-primary" />
        <h1 className="font-display text-xl font-bold">Verify a Certificate</h1>
      </div>
      <p className="mb-6 text-sm text-muted-foreground">
        Look up soulbound certificate NFTs issued to any wallet address. No account needed — this
        checks the record directly against what was minted on-chain.
      </p>

      <form onSubmit={handleSearch} className="mb-8 flex gap-2">
        <Input
          value={walletInput}
          onChange={(e) => setWalletInput(e.target.value)}
          placeholder="0x..."
          className="flex-1 font-mono text-sm"
        />
        <Button type="submit">
          <Search className="size-4" /> Verify
        </Button>
      </form>

      {isLoading && <Skeleton className="h-32 w-full" />}

      {!isLoading && hasSearched && certificates !== null && (
        <>
          {certificates.length === 0 ? (
            <p className="text-sm text-muted-foreground">No minted certificates found for this wallet.</p>
          ) : (
            <div className="flex flex-col gap-4">
              {certificates.map((cert, i) => (
                <Card key={i}>
                  <CardHeader>
                    <CardTitle className="text-base">{cert.courseTitle}</CardTitle>
                    <CardDescription>Issued to {cert.studentName}</CardDescription>
                  </CardHeader>
                  <CardContent className="flex flex-col gap-1.5 text-sm">
                    <p>
                      <span className="text-muted-foreground">Token ID:</span> #{cert.tokenId}
                    </p>
                    <p className="truncate">
                      <span className="text-muted-foreground">Contract:</span>{" "}
                      <span className="font-mono text-xs">{cert.contractAddress}</span>
                    </p>
                    <p>
                      <span className="text-muted-foreground">Minted:</span>{" "}
                      {new Date(cert.mintedAt).toLocaleDateString()}
                    </p>
                    <a
                      href={cert.blockExplorerUrl}
                      target="_blank"
                      rel="noopener noreferrer"
                      className="mt-1 inline-flex items-center gap-1.5 text-sm font-medium text-primary hover:underline"
                    >
                      View transaction on block explorer <ExternalLink className="size-3.5" />
                    </a>
                  </CardContent>
                </Card>
              ))}
            </div>
          )}

          {qrDataUrl && (
            <div className="mt-8 flex flex-col items-center gap-2 border-t border-border pt-6">
              {/* eslint-disable-next-line @next/next/no-img-element */}
              <img src={qrDataUrl} alt="QR code linking to this verification page" className="size-40" />
              <p className="text-xs text-muted-foreground">Scan to share this verification page</p>
            </div>
          )}
        </>
      )}
    </div>
  );
}
