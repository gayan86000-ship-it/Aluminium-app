import { useMemo, useState } from "react";
import { Calculator, FileText, Layers3, LockKeyhole, Ruler, Sparkles } from "lucide-react";

type Unit = "m" | "ft";

export default function App() {
  const [length, setLength] = useState("4");
  const [width, setWidth] = useState("3");
  const [unit, setUnit] = useState<Unit>("m");
  const [tileSize, setTileSize] = useState("2x2");

  const area = useMemo(() => {
    const l = Number(length);
    const w = Number(width);
    if (!Number.isFinite(l) || !Number.isFinite(w) || l <= 0 || w <= 0) return null;
    return l * w;
  }, [length, width]);

  const areaLabel = area === null ? "—" : area.toFixed(2) + " " + unit + "²";

  return (
    <main className="shell">
      <header className="topbar">
        <a className="brand" href="#" aria-label="CeilPro home">
          <span className="brand-mark"><Layers3 size={21} /></span>
          <span>Ceil<span>Pro</span></span>
        </a>
        <div className="top-actions">
          <span className="plan-pill"><Sparkles size={14} /> Free workspace</span>
          <button className="avatar" aria-label="Account">A</button>
        </div>
      </header>

      <section className="hero">
        <div className="hero-copy">
          <div className="eyebrow">CEILING ESTIMATION WORKSPACE</div>
          <h1>Plan better.<br /><em>Build smarter.</em></h1>
          <p>Calculate room areas, prepare material estimates and create professional quotations in one place.</p>
          <div className="hero-tags"><span><Ruler size={14} /> Metric & imperial</span><span><LockKeyhole size={14} /> Business-ready</span></div>
        </div>
        <div className="hero-art" aria-hidden="true">
          <div className="ceiling-grid"><i /><i /><i /><i /><i /><i /><i /><i /><i /></div>
          <div className="art-caption">SPACE PLANNING / 01</div>
        </div>
      </section>

      <section className="section-head">
        <div><div className="eyebrow">YOUR WORKSPACE</div><h2>Quick tools</h2></div>
        <span className="muted">Phase 1 · Foundation</span>
      </section>

      <section className="tool-grid">
        <article className="tool-card active">
          <span className="tool-icon"><Calculator size={20} /></span>
          <h3>Ceiling calculator</h3>
          <p>Start with room dimensions and area.</p>
          <span className="tool-link">Open calculator <span>↗</span></span>
        </article>
        <article className="tool-card locked">
          <span className="tool-icon"><FileText size={20} /></span>
          <h3>Quotations</h3>
          <p>Customer-ready estimates and PDF exports.</p>
          <span className="coming">Coming next</span>
        </article>
        <article className="tool-card locked">
          <span className="tool-icon"><Layers3 size={20} /></span>
          <h3>Material library</h3>
          <p>Your stock sizes, rates and wastage rules.</p>
          <span className="coming">Coming next</span>
        </article>
      </section>

      <section className="calculator-panel">
        <div className="panel-heading">
          <div><div className="eyebrow">ROOM MEASUREMENTS</div><h2>Area calculator</h2></div>
          <span className="step">01 / 03</span>
        </div>
        <div className="form-grid">
          <label>Length
            <div className="input-wrap"><input inputMode="decimal" value={length} onChange={e => setLength(e.target.value)} /><span>{unit}</span></div>
          </label>
          <label>Width
            <div className="input-wrap"><input inputMode="decimal" value={width} onChange={e => setWidth(e.target.value)} /><span>{unit}</span></div>
          </label>
          <label>Measurement unit
            <select value={unit} onChange={e => setUnit(e.target.value as Unit)}><option value="m">Metres (m)</option><option value="ft">Feet (ft)</option></select>
          </label>
          <label>Ceiling type
            <select value={tileSize} onChange={e => setTileSize(e.target.value)}><option value="2x2">2 × 2 grid</option><option value="2x4">2 × 4 grid</option><option value="custom">Custom / other</option></select>
          </label>
        </div>
        <div className="result-row">
          <div><span className="result-label">Room floor / ceiling area</span><strong>{areaLabel}</strong></div>
          <span className="result-note">Area only · material quantities are not enabled yet</span>
        </div>
        <p className="notice">Material quantities and quotation totals will be enabled after the exact ceiling system rules are verified. This preview does not generate a customer quotation.</p>
      </section>

      <footer><span>CEILPRO · INDEPENDENT PRODUCT</span><span>Designed for contractors and ceiling professionals</span></footer>
    </main>
  );
}
