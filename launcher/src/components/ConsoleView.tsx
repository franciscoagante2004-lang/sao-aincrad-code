import React, { useEffect, useRef } from 'react';
import { Copy, Terminal, Trash2 } from 'lucide-react';

interface ConsoleViewProps {
  logs: string[];
  onClear: () => void;
}

export const ConsoleView: React.FC<ConsoleViewProps> = ({ logs, onClear }) => {
  const endRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    endRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [logs]);

  const classifyLine = (line: string) => {
    if (/\[ERRO\]|ERROR|Exception|FATAL/i.test(line)) return 'err';
    if (/WARN/i.test(line)) return 'warn';
    if (/^\[(ModSync|Forge|Java|AutoConnect|Launcher|Minecraft)\]/i.test(line)) return 'sys';
    return '';
  };

  const handleCopy = () => {
    navigator.clipboard.writeText(logs.join('\n')).catch(() => {});
  };

  return (
    <section className="sao-panel">
      <div className="section-heading">
        <div className="section-title">
          <Terminal size={16} color="#38d6ff" />
          <span>Consola NerveGear & Forge Logs</span>
        </div>
        <div style={{ display: 'flex', gap: 8 }}>
          <button className="btn-secondary" style={{ padding: '6px 12px', fontSize: 12 }} onClick={handleCopy}>
            <Copy size={13} />
            <span>Copiar Logs</span>
          </button>
          <button className="btn-secondary btn-danger" style={{ padding: '6px 12px', fontSize: 12 }} onClick={onClear}>
            <Trash2 size={13} />
            <span>Limpar</span>
          </button>
        </div>
      </div>

      <div className="console-box">
        {logs.length === 0 ? (
          <div style={{ color: '#5d7390' }}>
            Nenhum log ainda. Clica em LINK START ou Sincronizar Mods para ver a saída em tempo real do Forge 1.20.1.
          </div>
        ) : (
          logs.map((line, idx) => (
            <div key={idx} className={`console-line ${classifyLine(line)}`}>
              {line}
            </div>
          ))
        )}
        <div ref={endRef} />
      </div>
    </section>
  );
};
