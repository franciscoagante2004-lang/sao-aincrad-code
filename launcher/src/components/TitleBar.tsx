import React from 'react';
import { Minus, Square, X } from 'lucide-react';

interface TitleBarProps {
  packVersion?: string;
}

export const TitleBar: React.FC<TitleBarProps> = ({ packVersion }) => {
  return (
    <header className="titlebar">
      <div className="titlebar-brand">
        <span className="titlebar-diamond" />
        <span>SAO // AINCRAD LAUNCHER</span>
        <span className="titlebar-tag">1.20.1 FORGE</span>
        {packVersion && <span className="titlebar-tag">v{packVersion}</span>}
      </div>

      <div className="titlebar-controls">
        <button
          className="titlebar-btn"
          title="Minimizar"
          onClick={() => window.saoLauncher?.window.minimize()}
        >
          <Minus size={14} />
        </button>
        <button
          className="titlebar-btn"
          title="Maximizar"
          onClick={() => window.saoLauncher?.window.maximize()}
        >
          <Square size={12} />
        </button>
        <button
          className="titlebar-btn close"
          title="Fechar"
          onClick={() => window.saoLauncher?.window.close()}
        >
          <X size={15} />
        </button>
      </div>
    </header>
  );
};
