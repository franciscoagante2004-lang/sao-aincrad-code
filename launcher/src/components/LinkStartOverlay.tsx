import React from 'react';

interface LinkStartOverlayProps {
  visible: boolean;
  message: string;
}

export const LinkStartOverlay: React.FC<LinkStartOverlayProps> = ({ visible, message }) => {
  if (!visible) return null;
  return (
    <div className="link-start-overlay">
      <div className="link-start-rings" />
      <div className="link-start-text">LINK START</div>
      <div className="link-start-sub">{message}</div>
    </div>
  );
};
