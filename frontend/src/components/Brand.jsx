
import { Link } from 'react-router-dom';

export function BrandMark({ className = '' }) {
  return (
    <svg
      className={className}
      width="44"
      height="44"
      viewBox="0 0 64 64"
      fill="none"
      xmlns="http://www.w3.org/2000/svg"
      aria-hidden="true"
    >
      {/* Left leaf */}
      <path
        d="M29 31C15 31 7 21 9 7C23 7 34 14 35 27"
        fill="#236B35"
      />

      {/* Right leaf */}
      <path
        d="M34 29C34 14 45 6 59 8C59 23 50 34 37 35"
        fill="#78A96B"
      />

      {/* Lower leaf */}
      <path
        d="M29 38C18 35 12 42 13 54C25 54 33 48 34 39"
        fill="#4A9A50"
      />

      {/* Leaf veins */}
      <path
        d="M14 12C21 19 26 24 34 32M53 13C46 20 41 26 35 34M18 49L32 38"
        stroke="#EAF3E2"
        strokeWidth="2"
        strokeLinecap="round"
      />

      {/* Main stem */}
      <path
        d="M32 29C33 39 32 47 27 56"
        stroke="#123D21"
        strokeWidth="3"
        strokeLinecap="round"
      />
    </svg>
  );
}

export default function Brand() {
  return (
    <Link
      className="brand"
      to="/"
      aria-label="FoodBridge home"
    >
      <BrandMark className="brand-mark" />

      <span className="brand-copy">
        <span className="brand-name">
          FoodBridge
        </span>

        <span className="brand-tagline">
          Share Food • Share Hope
        </span>
      </span>
    </Link>
  );
}
