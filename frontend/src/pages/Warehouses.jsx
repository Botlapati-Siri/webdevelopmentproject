import React, { useEffect, useState, useContext } from 'react';
import axios from 'axios';
import { Plus, Warehouse } from 'lucide-react';
import { AuthContext } from '../context/AuthContext';

const Warehouses = () => {
  const { user } = useContext(AuthContext);
  const [warehouses, setWarehouses] = useState([]);
  const [form, setForm] = useState({ name: '', location: '', capacity: '' });

  const load = async () => setWarehouses((await axios.get('/api/warehouses')).data);
  useEffect(() => { load(); }, []);

  const submit = async (event) => {
    event.preventDefault();
    await axios.post('/api/warehouses', {...form, capacity: parseInt(form.capacity)});
    setForm({ name: '', location: '', capacity: '' });
    load();
  };

  return (
    <div className="space-y-6">
      <div><h2 className="text-3xl font-extrabold text-white">Warehouses</h2><p className="text-slate-400 text-sm mt-1">Locations and storage capacity.</p></div>
      {user?.role === 'ADMIN' && (
      <form onSubmit={submit} className="glass-card p-5 rounded-2xl border border-slate-800 grid md:grid-cols-4 gap-3">
        <input value={form.name} onChange={e => setForm({...form, name:e.target.value})} placeholder="Warehouse name" required className="px-4 py-3 bg-slate-900 border border-slate-700 rounded-xl text-white" />
        <input value={form.location} onChange={e => setForm({...form, location:e.target.value})} placeholder="Location" required className="px-4 py-3 bg-slate-900 border border-slate-700 rounded-xl text-white" />
        <input value={form.capacity} onChange={e => setForm({...form, capacity:e.target.value})} placeholder="Capacity" type="number" min="1" required className="px-4 py-3 bg-slate-900 border border-slate-700 rounded-xl text-white" />
        <button className="px-4 py-3 bg-brand-600 text-white rounded-xl flex items-center justify-center gap-2"><Plus className="w-4 h-4" />Add Warehouse</button>
      </form>
      )}
      <div className="grid md:grid-cols-3 gap-4">{warehouses.map(w => (
        <div key={w.id} className="glass-card p-5 rounded-2xl border border-slate-800"><div className="flex items-center gap-3"><Warehouse className="w-5 h-5 text-brand-400" /><h3 className="text-white font-semibold">{w.name}</h3></div><p className="text-slate-400 text-sm mt-3">{w.location}</p><p className="text-slate-300 text-sm mt-1">Capacity: {w.capacity.toLocaleString()}</p></div>
      ))}</div>
    </div>
  );
};

export default Warehouses;
