import ReactMarkdown from 'react-markdown';

/** Safe Markdown rendering (raw HTML is not rendered, so no XSS). */
export function MarkdownView({ children }: { children: string }) {
  return (
    <div className="markdown-body text-sm leading-relaxed text-zinc-300">
      <ReactMarkdown>{children}</ReactMarkdown>
    </div>
  );
}
