import React, { useEffect, useState } from 'react';
import axios from 'axios';
import { Plus, Trash2, Tags } from 'lucide-react';

const Categories = () => {
  const [categories, setCategories] = useState([]);
  const [form, setForm] = useState({ name: '', description: '', active: true });

  const load = async () => {
    const response = await axios.get('/api/categories');
    setCategories(response.data);
  };

  useEffect(() => { load(); }, []);

  const submit = async (event) => {
    event.preventEvent?.();
    event.preventDefault();
    await axios.post('/api/categories', form);
    setForm({ name: '', description: '', active: true });
    load();
  };

  const remove = async (id) => {
    if (!window.confirm('Deactivate this category?')) return;
    await axios.delete(`/api/categories/${id}`);
    load();
  };

  return (
    <div className="space-y-6">
      <div>
        <h2 className="text-3xl font-extrabold text-white">Categories</h2>
        <p className="text-slate-400 text-sm mt-1">Manage product classification.</p>
      </div>
      <form onSubmit={submit} className="glass-card p-5 rounded-2xl border border-slate-800 grid md:grid-cols-3 gap-3">
        <input value={form.name} onChange={e => setForm({...form, name: e.target.value})} placeholder="Category name" required className="px-4 py-3 bg-slate-900 border border-slate-700 rounded-xl text-white" />
        <input value={form.description} onChange={e => setForm({...form, description: e.target.value})} placeholder="Description" className="px-4 py-3 bg-slate-900 border border-slate-700 rounded-xl text-white" />
        <button className="px-4 py-3 bg-brand-600 text-white rounded-xl flex items-center justify-center gap-2"><Plus className="w-4 h-4" />Add Category</button>
      </form>
      <div className="glass-card rounded-2xl border border-slate-800 overflow-hidden">
        {categories.map(category => (
          <div key={category.id} className="p-5 border-b border-slate-800 flex items-center justify-between">
            <div className="flex items-center gap-3"><Tags className="w-5 h-5 text-brand-400" /><div><p className="text-white font-semibold">{category.name}</p><p className="text-slate-500 text-xs">{category.description}</p></div></div>
            <button onClick={() => remove(category.id)} className="p-2 text-rose-400 hover:bg-rose-500/10 rounded-lg"><Trash2 className="w-4 h-4" /></button>
          </div>
        ))}
      </div>
    </div>
  );
};

export default Categories;
