interface BrandMarkProps {
  size?: number;
}

/**
 * Isotipo geométrico preliminar de Óptica Cruz:
 * Retícula óptica + cruz central de precisión en escala azul corporativo.
 */
export function BrandMark({ size = 40 }: BrandMarkProps) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 64 64"
      fill="none"
      aria-hidden="true"
      style={{ flexShrink: 0 }}
    >
      <rect width="64" height="64" rx="16" fill="#133B73" />
      <rect x="1.5" y="1.5" width="61" height="61" rx="14.5" stroke="rgba(199,220,251,0.28)" strokeWidth="2" />
      <circle cx="32" cy="32" r="19" stroke="#5C9CF2" strokeWidth="3" />
      <circle cx="32" cy="32" r="10.5" stroke="#E7F0FD" strokeWidth="1.8" strokeDasharray="3.5 3" />
      <path d="M32 16V48M16 32H48" stroke="#FFFFFF" strokeWidth="3.2" strokeLinecap="round" />
      <circle cx="32" cy="32" r="3.4" fill="#5C9CF2" />
    </svg>
  );
}
