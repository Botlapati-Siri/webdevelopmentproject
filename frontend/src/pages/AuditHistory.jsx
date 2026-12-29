import React, { useEffect, useState } from 'react';
import axios from 'axios';
import { History } from 'lucide-react';

const AuditHistory = () => {
  const [logs, setLogs] = useState([]);
  useEffect(() => { axios.get('/api/audit').then(r => setLogs(r.data)).catch(() => setLogs([])); }, []);
  return (
    <div className="space-y-6">
      <div><h2 className="text-3xl font-extrabold text-white">Audit History</h2><p className="text-slate-400 text-sm mt-1">Security and inventory activity records.</p></div>
      <div className="glass-card rounded-2xl border border-slate-800 overflow-hidden">
        {logs.map(log => <div key={log.id} className="p-5 border-b border-slate-800 flex gap-3"><History className="w-5 h-5 text-brand-400" /><div><p className="text-slate-300 text-sm">{log.details}</p><p className="text-slate-500 text-xs">{log.action} - {log.username} - {new Date(log.timestamp).toLocaleString()}</p></div></div>)}
        {logs.length === 0 && <p className="p-8 text-center text-slate-500">No audit records.</p>}
      </div>
    </div>
  );
};

export default AuditHistory;
