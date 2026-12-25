// Light sound effect for quizzes - uses the Web Audio API already available in the browser, no need
// for a separate audio file or any extra dependency. "correct" is a pleasant 3-note sequence (a major
// arpeggio); "wrong" is a neutral "bloop" sound, meant not to feel like a reprimand.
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
    // Web Audio isn't available (e.g. an old browser, autoplay policy) - skip the sound, don't block the UI.
  }
}
