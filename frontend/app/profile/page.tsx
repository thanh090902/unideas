"use client";

import { useEffect, useState } from "react";
import toast from "react-hot-toast";
import { Wallet, CheckCircle2, ExternalLink, MailWarning, Pencil } from "lucide-react";
import { walletApi } from "@/lib/api/wallet";
import { usersApi } from "@/lib/api/users";
import { apiErrorMessage } from "@/lib/axiosClient";
import { useRequireRole } from "@/hooks/useRequireRole";
import { useAuth } from "@/components/AuthProvider";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";

// EIP-1193 provider injected by MetaMask - khong dung thu vien ngoai (ethers/wagmi) vi chi can
// eth_requestAccounts + personal_sign, vanilla JS la du (xem CLAUDE.md: khong them dependency
// moi neu lam duoc bang cai da co).
type EthereumProvider = {
  request: (args: { method: string; params?: unknown[] }) => Promise<unknown>;
};

function getEthereumProvider(): EthereumProvider | null {
  if (typeof window === "undefined") return null;
  return (window as unknown as { ethereum?: EthereumProvider }).ethereum ?? null;
}

export default function ProfilePage() {
  const { ready } = useRequireRole();
  const { user, refreshUser } = useAuth();

  const [walletAddress, setWalletAddress] = useState<string | null>(null);
  const [walletVerified, setWalletVerified] = useState(false);
  const [isLoadingStatus, setIsLoadingStatus] = useState(true);
  const [isConnecting, setIsConnecting] = useState(false);

  const [isEditing, setIsEditing] = useState(false);
  const [editFullName, setEditFullName] = useState("");
  const [editEmail, setEditEmail] = useState("");
  const [isSavingProfile, setIsSavingProfile] = useState(false);

  function startEdit() {
    setEditFullName(user?.fullName ?? "");
    setEditEmail(user?.email ?? "");
    setIsEditing(true);
  }

  async function handleSaveProfile(e: React.FormEvent) {
    e.preventDefault();
    setIsSavingProfile(true);
    try {
      const emailChanged = editEmail.trim().toLowerCase() !== user?.email.toLowerCase();
      await usersApi.updateMe({ fullName: editFullName.trim(), email: editEmail.trim() });
      await refreshUser();
      setIsEditing(false);
      if (emailChanged) {
        toast.success("Profile updated. We sent a verification link to your new email.");
      } else {
        toast.success("Profile updated");
      }
    } catch (err) {
      toast.error(apiErrorMessage(err, "Could not update profile"));
    } finally {
      setIsSavingProfile(false);
    }
  }

  useEffect(() => {
    if (!ready) return;
    walletApi
      .status()
      .then((status) => {
        setWalletAddress(status.address);
        setWalletVerified(status.verified);
      })
      .catch((err) => toast.error(apiErrorMessage(err, "Could not load wallet status")))
      .finally(() => setIsLoadingStatus(false));
  }, [ready]);

  async function handleConnectMetaMask() {
    const ethereum = getEthereumProvider();
    if (!ethereum) {
      toast.error("MetaMask not detected - install the browser extension first");
      return;
    }

    setIsConnecting(true);
    try {
      const accounts = (await ethereum.request({ method: "eth_requestAccounts" })) as string[];
      const address = accounts[0];
      if (!address) {
        toast.error("No wallet account selected in MetaMask");
        return;
      }

      const { message } = await walletApi.linkNonce(address);
      const signature = (await ethereum.request({
        method: "personal_sign",
        params: [message, address],
      })) as string;

      await walletApi.linkVerify(signature);

      setWalletAddress(address.toLowerCase());
      setWalletVerified(true);
      toast.success("Wallet linked successfully");
    } catch (err) {
      toast.error(apiErrorMessage(err, "Could not link wallet"));
    } finally {
      setIsConnecting(false);
    }
  }

  if (!ready) return null;

  return (
    <div className="mx-auto max-w-2xl px-4 py-10 sm:px-6">
      <h1 className="mb-6 font-display text-xl font-bold">Profile</h1>

      <Card className="mb-6">
        <CardHeader className="flex flex-row items-center justify-between">
          <CardTitle>Account</CardTitle>
          {!isEditing && (
            <Button type="button" variant="ghost" size="sm" onClick={startEdit}>
              <Pencil className="size-3.5" /> Edit
            </Button>
          )}
        </CardHeader>
        <CardContent className="flex flex-col gap-3">
          {user?.active === false && (
            <div className="flex items-center gap-2.5 rounded-lg border border-accent-foreground/30 bg-accent/60 px-4 py-3 text-sm">
              <MailWarning className="size-4.5 shrink-0 text-accent-foreground" />
              <span>
                We sent a verification link to <strong>{user.email}</strong>. Verify it before your next login.
              </span>
            </div>
          )}

          {isEditing ? (
            <form onSubmit={handleSaveProfile} className="flex flex-col gap-3">
              <div>
                <label className="mb-1 block text-xs font-medium text-muted-foreground">Full name</label>
                <Input
                  required
                  maxLength={150}
                  value={editFullName}
                  onChange={(e) => setEditFullName(e.target.value)}
                />
              </div>
              <div>
                <label className="mb-1 block text-xs font-medium text-muted-foreground">Email</label>
                <Input
                  required
                  type="email"
                  value={editEmail}
                  onChange={(e) => setEditEmail(e.target.value)}
                />
              </div>
              <div className="flex gap-2">
                <Button type="submit" size="sm" disabled={isSavingProfile}>
                  {isSavingProfile ? "Saving..." : "Save changes"}
                </Button>
                <Button type="button" variant="outline" size="sm" onClick={() => setIsEditing(false)}>
                  Cancel
                </Button>
              </div>
            </form>
          ) : (
            <div className="flex flex-col gap-1 text-sm">
              <p>
                <span className="text-muted-foreground">Name:</span> {user?.fullName}
              </p>
              <p>
                <span className="text-muted-foreground">Email:</span> {user?.email}
              </p>
              <p>
                <span className="text-muted-foreground">Role:</span> {user?.role}
              </p>
            </div>
          )}
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle className="flex items-center gap-2">
            <Wallet className="size-4.5" /> Wallet
          </CardTitle>
          <CardDescription>
            Link a MetaMask wallet to your account. Course certificates will be issued as
            non-transferable NFTs to this wallet once you complete a course.
          </CardDescription>
        </CardHeader>
        <CardContent>
          {isLoadingStatus ? (
            <Skeleton className="h-10 w-full" />
          ) : walletVerified && walletAddress ? (
            <div className="flex items-center gap-2.5 rounded-lg border border-success/40 bg-success/10 px-4 py-3 text-sm">
              <CheckCircle2 className="size-4.5 shrink-0 text-success" />
              <span className="flex-1 truncate font-mono">{walletAddress}</span>
              <a
                href={`https://amoy.polygonscan.com/address/${walletAddress}`}
                target="_blank"
                rel="noopener noreferrer"
                className="shrink-0 text-muted-foreground hover:text-foreground"
                aria-label="View on block explorer"
              >
                <ExternalLink className="size-4" />
              </a>
            </div>
          ) : (
            <div className="flex flex-col gap-3">
              <p className="text-sm text-muted-foreground">No wallet linked yet.</p>
              <Button onClick={handleConnectMetaMask} disabled={isConnecting} className="self-start">
                {isConnecting ? "Connecting..." : "Connect MetaMask"}
              </Button>
            </div>
          )}
        </CardContent>
      </Card>
    </div>
  );
}
