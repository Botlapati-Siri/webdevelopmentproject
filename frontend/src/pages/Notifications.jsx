import React, { useEffect, useState } from 'react';
import axios from 'axios';
import { Bell, Check } from 'lucide-react';

const Notifications = () => {
  const [notifications, setNotifications] = useState([]);
  const load = async () => setNotifications((await axios.get('/api/notifications')).data);
  useEffect(() => { load(); }, []);
  const read = async (id) => { await axios.put(`/api/notifications/${id}/read`); load(); };

  return (
    <div className="space-y-6">
      <div><h2 className="text-3xl font-extrabold text-white">Notifications</h2><p className="text-slate-400 text-sm mt-1">Low-stock and system alerts.</p></div>
      <div className="glass-card rounded-2xl border border-slate-800 overflow-hidden">
        {notifications.map(n => (
          <div key={n.id} className={`p-5 border-b border-slate-800 flex items-center justify-between ${n.read ? '' : 'bg-brand-500/5'}`}>
            <div className="flex items-center gap-3"><Bell className="w-5 h-5 text-amber-400" /><div><p className="text-white text-sm">{n.message}</p><p className="text-slate-500 text-xs">{n.type} - {new Date(n.createdAt).toLocaleString()}</p></div></div>
            {!n.read && <button onClick={() => read(n.id)} className="px-3 py-2 text-emerald-400 border border-emerald-500/20 rounded-lg flex gap-2"><Check className="w-4 h-4" />Mark read</button>}
          </div>
        ))}
        {notifications.length === 0 && <p className="p-8 text-center text-slate-500">No notifications.</p>}
      </div>
    </div>
  );
};

export default Notifications;
