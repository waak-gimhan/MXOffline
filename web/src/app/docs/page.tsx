export default function DocsSupportPage() {
  return (
    <div className="space-y-8">
      <div>
        <h1 className="text-3xl font-bold text-white">Documentation &amp; Support</h1>
        <p className="mt-1 text-sm text-slate-300">
          Guide for using MX Offline Media Player on Android and integrating with the companion REST API.
        </p>
      </div>

      <section className="space-y-3 rounded-2xl border border-slate-800 bg-surface p-6">
        <h2 className="text-xl font-semibold text-white">1. Importing Local Videos (Offline-First)</h2>
        <ol className="list-inside list-decimal space-y-2 text-sm text-slate-300">
          <li>Open the <strong>Library</strong> tab in the Android app.</li>
          <li>Tap <strong>Add Folder</strong> to grant Storage Access Framework (SAF) permission to your Movies or TV Series folders, or <strong>Import Videos</strong> for single files.</li>
          <li>The background scanner indexes durations, codecs, thumbnails, and auto-organizes TV episodes (<code>S01E02</code>, <code>1x02</code>, <code>Season X/Episode Y</code>).</li>
          <li>Tap the edit icon on any movie or episode at any time to correct titles, seasons, or episode numbers.</li>
        </ol>
      </section>

      <section className="space-y-3 rounded-2xl border border-slate-800 bg-surface p-6">
        <h2 className="text-xl font-semibold text-white">2. Player Gestures &amp; Subtitles</h2>
        <ul className="list-inside list-disc space-y-2 text-sm text-slate-300">
          <li><strong>Left vertical swipe:</strong> Brightness adjustment.</li>
          <li><strong>Right vertical swipe:</strong> Media volume adjustment.</li>
          <li><strong>Horizontal swipe / double-tap edges:</strong> Precision scrubbing and ±10s seek.</li>
          <li><strong>Subtitles:</strong> Load local <code>.srt</code> / <code>.vtt</code> files or search the companion website, adjust live timing sync in <code>±100ms</code> / <code>±500ms</code> increments, and customize font size, color, position, and background opacity.</li>
        </ul>
      </section>

      <section className="space-y-3 rounded-2xl border border-slate-800 bg-surface p-6">
        <h2 className="text-xl font-semibold text-white">3. Companion REST API Endpoints</h2>
        <div className="overflow-x-auto text-xs text-slate-300">
          <table className="w-full border-collapse text-left">
            <thead>
              <tr className="border-b border-slate-700 text-slate-400">
                <th className="py-2 pr-4">Method</th>
                <th className="py-2 pr-4">Endpoint</th>
                <th className="py-2">Purpose</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-800">
              <tr><td className="py-2 pr-4 text-accent">POST</td><td className="py-2 pr-4">/api/v1/auth/register</td><td>Create companion account &amp; JWT tokens</td></tr>
              <tr><td className="py-2 pr-4 text-accent">POST</td><td className="py-2 pr-4">/api/v1/auth/login</td><td>Sign in &amp; receive access + refresh tokens</td></tr>
              <tr><td className="py-2 pr-4 text-accent">GET</td><td className="py-2 pr-4">/api/v1/subtitles/search</td><td>Search subtitles by title, season, episode, language</td></tr>
              <tr><td className="py-2 pr-4 text-accent">GET</td><td className="py-2 pr-4">/api/v1/subtitles/{'{id}'}/download</td><td>Download validated UTF-8 SRT/VTT with SHA-256 header</td></tr>
              <tr><td className="py-2 pr-4 text-accent">POST</td><td className="py-2 pr-4">/api/v1/subtitles</td><td>Upload licensed subtitle (authenticated)</td></tr>
              <tr><td className="py-2 pr-4 text-accent">GET/POST</td><td className="py-2 pr-4">/api/v1/watchlist</td><td>Sync personal watchlist (authenticated)</td></tr>
            </tbody>
          </table>
        </div>
      </section>
    </div>
  );
}
