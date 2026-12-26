let audio

/** Browsers allow sound only after a click, so call this from the click that switches sound on. */
export function enableSound() {
  audio ??= new AudioContext()
  audio.resume()
}

/** Two short tones, made by the browser, so no sound file is needed. */
export function playChime() {
  if (!audio) return
  for (const [frequency, delay] of [[660, 0], [880, 0.18]]) {
    const tone = audio.createOscillator()
    const volume = audio.createGain()
    const start = audio.currentTime + delay
    tone.frequency.value = frequency
    volume.gain.setValueAtTime(0.3, start)
    volume.gain.exponentialRampToValueAtTime(0.001, start + 0.4)
    tone.connect(volume).connect(audio.destination)
    tone.start(start)
    tone.stop(start + 0.4)
  }
}
