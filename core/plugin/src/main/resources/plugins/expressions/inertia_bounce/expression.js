/**
 * Inertia bounce expression preset.
 * Returns the base value with a decaying sinusoidal bounce.
 * Variables: time, value, velocity, amp, freq, decay.
 */
value + (velocity * amp) * sin(time * freq * 2.0 * PI) / exp(decay * time)
