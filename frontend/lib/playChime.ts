// Hieu ung am thanh nhe cho quiz - dung Web Audio API co san trong trinh duyet, khong can file
// audio rieng hay them dependency nao. "correct" la 1 chuoi 3 not vui tai (arpeggio trưởng);
// "wrong" la 1 tieng "bloop" trung tinh, khong tao cam giac bi che trach.
export function playChime(kind: "correct" | "wrong") {
  if (typeof window === "undefined") return;

  try {
    const AudioContextClass = window.AudioContext || (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext;
    const ctx = new AudioContextClass();
    const notes = kind === "correct" ? [523.25, 659.25, 783.99] : [392, 349.23];

    notes.forEach((freq, i) => {
      const osc = ctx.createOscillator();
      const gain = ctx.createGain();
      osc.type = "sine";
      osc.frequency.value = freq;
      const start = ctx.currentTime + i * 0.09;
      gain.gain.setValueAtTime(0, start);
      gain.gain.linearRampToValueAtTime(0.15, start + 0.02);
      gain.gain.exponentialRampToValueAtTime(0.001, start + 0.3);
      osc.connect(gain).connect(ctx.destination);
      osc.start(start);
      osc.stop(start + 0.32);
    });

    setTimeout(() => ctx.close().catch(() => {}), 800);
  } catch {
    // Web Audio khong kha dung (VD trinh duyet cu, autoplay policy) - bo qua am thanh, khong chan UI.
  }
}
