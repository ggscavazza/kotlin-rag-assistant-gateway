import { FormEvent, useEffect, useState } from "react";

interface Citation {
  documentTitle: string;
  chunkIndex: number;
  score: number;
  excerpt: string;
}

interface DocSummary {
  id: string;
  title: string;
  chunkCount: number;
}

interface AskResponse {
  answer: string;
  provider: string;
  latencyMs: number;
  estimatedTokens: number;
  citations: Citation[];
}

export default function App() {
  const [docs, setDocs] = useState<DocSummary[]>([]);
  const [title, setTitle] = useState("");
  const [content, setContent] = useState("");
  const [question, setQuestion] = useState("");
  const [streaming, setStreaming] = useState(false);
  const [answer, setAnswer] = useState("");
  const [meta, setMeta] = useState<AskResponse | null>(null);

  async function loadDocs() {
    const res = await fetch("/api/v1/documents");
    if (res.ok) setDocs((await res.json()) as DocSummary[]);
  }

  useEffect(() => {
    void loadDocs();
  }, []);

  async function handleUpload(e: FormEvent) {
    e.preventDefault();
    const res = await fetch("/api/v1/documents", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ title, content }),
    });
    if (res.ok) {
      setTitle("");
      setContent("");
      await loadDocs();
    }
  }

  function handleAsk(e: FormEvent) {
    e.preventDefault();
    if (!question.trim()) return;
    setAnswer("");
    setMeta(null);
    setStreaming(true);

    const es = new EventSource(`/api/v1/stream?q=${encodeURIComponent(question.trim())}`);
    es.addEventListener("token", (evt) => {
      const payload = JSON.parse((evt as MessageEvent<string>).data) as { token: string };
      setAnswer((prev) => prev + payload.token);
    });
    es.addEventListener("done", (evt) => {
      setMeta(JSON.parse((evt as MessageEvent<string>).data) as AskResponse);
      setStreaming(false);
      es.close();
    });
    es.onerror = () => {
      setStreaming(false);
      es.close();
    };
  }

  return (
    <div className="min-h-screen bg-slate-950 text-slate-100">
      <header className="border-b border-slate-800 bg-slate-900/80 backdrop-blur">
        <div className="max-w-5xl mx-auto px-4 py-4">
          <h1 className="text-lg font-bold">Kotlin RAG Assistant PWA</h1>
          <p className="text-xs text-slate-400">Ktor · Flow&lt;String&gt; SSE · Rate Limiting · Circuit Breaker</p>
        </div>
      </header>

      <main className="max-w-5xl mx-auto px-4 py-6 grid grid-cols-1 lg:grid-cols-3 gap-6">
        <section className="space-y-4">
          <form onSubmit={handleUpload} className="rounded-xl bg-slate-900 border border-slate-800 p-4 space-y-3">
            <h2 className="text-sm font-semibold">Index Markdown Document</h2>
            <input required placeholder="Document title" value={title} onChange={(e) => setTitle(e.target.value)} className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-xs" />
            <textarea required rows={4} placeholder="Paste Markdown content..." value={content} onChange={(e) => setContent(e.target.value)} className="w-full rounded-lg bg-slate-950 border border-slate-700 px-3 py-2 text-xs" />
            <button type="submit" className="w-full rounded-lg bg-violet-600 hover:bg-violet-500 py-2 text-xs font-semibold">Upload &amp; Chunk</button>
          </form>

          <div className="rounded-xl bg-slate-900 border border-slate-800 p-4">
            <h2 className="text-sm font-semibold mb-2">Indexed Docs ({docs.length})</h2>
            <ul className="space-y-1.5 text-xs text-slate-300">
              {docs.map((d) => (
                <li key={d.id} className="flex justify-between">
                  <span className="truncate">{d.title}</span>
                  <span className="text-slate-500">{d.chunkCount} ch</span>
                </li>
              ))}
            </ul>
          </div>
        </section>

        <section className="lg:col-span-2 space-y-4">
          <form onSubmit={handleAsk} className="flex gap-2">
            <input
              required
              placeholder="Ask about your indexed documentation..."
              value={question}
              onChange={(e) => setQuestion(e.target.value)}
              className="flex-1 rounded-lg bg-slate-900 border border-slate-700 px-3 py-2.5 text-sm"
            />
            <button type="submit" disabled={streaming} className="rounded-lg bg-violet-600 hover:bg-violet-500 disabled:opacity-50 px-5 text-sm font-semibold">
              {streaming ? "Streaming..." : "Ask"}
            </button>
          </form>

          <div className="rounded-xl bg-slate-900 border border-slate-800 p-5 min-h-[240px] whitespace-pre-wrap text-sm leading-relaxed">
            {answer || <span className="text-slate-500">Ask a question to start streaming via SSE Flow&lt;String&gt;.</span>}
          </div>

          {meta && (
            <div className="rounded-xl bg-slate-900 border border-slate-800 p-4 space-y-2">
              <div className="flex flex-wrap gap-2 text-[11px]">
                <span className="px-2 py-0.5 rounded bg-violet-500/20 text-violet-300">provider: {meta.provider}</span>
                <span className="px-2 py-0.5 rounded bg-slate-800 text-slate-300">{meta.latencyMs}ms</span>
                <span className="px-2 py-0.5 rounded bg-slate-800 text-slate-300">~{meta.estimatedTokens} tokens</span>
              </div>
              <div className="text-xs text-slate-400">
                Sources: {meta.citations.map((c) => `${c.documentTitle} (#${c.chunkIndex}, score ${c.score})`).join(" · ")}
              </div>
            </div>
          )}
        </section>
      </main>
    </div>
  );
}
