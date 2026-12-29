import React, { useEffect, useState } from 'react';
import axios from 'axios';
import { ArrowDownToLine, ArrowUpFromLine, PackagePlus } from 'lucide-react';

const StockMovement = () => {
  const [type, setType] = useState('INWARD');
  const [products, setProducts] = useState([]);
  const [warehouses, setWarehouses] = useState([]);
  const [suppliers, setSuppliers] = useState([]);
  const [transactions, setTransactions] = useState([]);
  const [form, setForm] = useState({ productId: '', warehouseId: '', quantity: '', supplierId: '', reason: '', idempotencyKey: '' });
  const [message, setMessage] = useState('');

  const load = async () => {
    const [productRes, warehouseRes, supplierRes, transactionRes] = await Promise.all([
      axios.get('/api/products'),
      axios.get('/api/warehouses'),
      axios.get('/api/suppliers'),
      axios.get('/api/inventory/transactions')
    ]);
    setProducts(productRes.data);
    setWarehouses(warehouseRes.data);
    setSuppliers(supplierRes.data);
    setTransactions(transactionRes.data);
  };

  useEffect(() => { load(); }, []);

  const submit = async (event) => {
    event.preventDefault();
    try {
      const key = form.idempotencyKey || `stock-${Date.now()}-${crypto.randomUUID?.() || Math.random()}`;
      await axios.post(`/api/inventory/${type.toLowerCase()}`, {
        productId: Number(form.productId),
        warehouseId: Number(form.warehouseId),
        quantity: Number(form.quantity),
        reason: form.reason,
        idempotencyKey: key
      });
      setMessage(`${type} transaction recorded successfully.`);
      setForm({ productId: '', warehouseId: '', quantity: '', supplierId: '', reason: '', idempotencyKey: '' });
      load();
    } catch (error) {
      setMessage(error.response?.data?.message || 'Stock transaction failed.');
    }
  };

  return (
    <div className="space-y-6">
      <div>
        <h2 className="text-3xl font-extrabold text-white">Stock Movement</h2>
        <p className="text-slate-400 text-sm mt-1">Record inward receipts and outward issues.</p>
      </div>
      <div className="flex gap-3">
        <button onClick={() => setType('INWARD')} className={`px-4 py-3 rounded-xl flex gap-2 ${type === 'INWARD' ? 'bg-brand-600 text-white' : 'bg-slate-900 text-slate-300 border border-slate-800'}`}><ArrowDownToLine className="w-5 h-5" />Stock Inward</button>
        <button onClick={() => setType('OUTWARD')} className={`px-4 py-3 rounded-xl flex gap-2 ${type === 'OUTWARD' ? 'bg-brand-600 text-white' : 'bg-slate-900 text-slate-300 border border-slate-800'}`}><ArrowUpFromLine className="w-5 h-5" />Stock Outward</button>
      </div>
      <form onSubmit={submit} className="glass-card p-6 rounded-3xl border border-slate-800 grid md:grid-cols-2 gap-4">
        <select value={form.productId} onChange={e => setForm({...form, productId:e.target.value})} required className="px-4 py-3 bg-slate-900 border border-slate-700 rounded-xl text-white">
          <option value="">Select product</option>
          {products.map(product => <option key={product.id} value={product.id}>{product.name} ({product.sku})</option>)}
        </select>
        <select value={form.warehouseId} onChange={e => setForm({...form, warehouseId:e.target.value})} required className="px-4 py-3 bg-slate-900 border border-slate-700 rounded-xl text-white">
          <option value="">Select warehouse</option>
          {warehouses.filter(w => w.active !== false).map(warehouse => <option key={warehouse.id} value={warehouse.id}>{warehouse.name}</option>)}
        </select>
        {type === 'INWARD' && (
          <select value={form.supplierId} onChange={e => setForm({...form, supplierId:e.target.value})} className="px-4 py-3 bg-slate-900 border border-slate-700 rounded-xl text-white">
            <option value="">Select supplier (optional)</option>
            {suppliers.filter(s => s.active !== false).map(supplier => <option key={supplier.id} value={supplier.id}>{supplier.name}</option>)}
          </select>
        )}
        <input type="number" min="1" value={form.quantity} onChange={e => setForm({...form, quantity:e.target.value})} placeholder="Quantity" required className="px-4 py-3 bg-slate-900 border border-slate-700 rounded-xl text-white" />
        <input value={form.reason} onChange={e => setForm({...form, reason:e.target.value})} placeholder="Reason" required className="px-4 py-3 bg-slate-900 border border-slate-700 rounded-xl text-white md:col-span-2" />
        <button className="md:col-span-2 px-4 py-3 bg-brand-600 text-white rounded-xl flex items-center justify-center gap-2"><PackagePlus className="w-5 h-5" />Record {type}</button>
      </form>
      {message && <p className="p-4 rounded-xl border border-slate-700 text-slate-300">{message}</p>}
      <div className="glass-card rounded-2xl border border-slate-800 overflow-hidden">
        {transactions.slice(0, 20).map(transaction => (
          <div key={transaction.id} className="p-4 border-b border-slate-800 flex justify-between text-sm">
            <span className="text-white">{transaction.transactionId} - {transaction.product?.name}</span>
            <span className="text-slate-400">{transaction.type}: {transaction.quantity} at {transaction.warehouse?.name}</span>
          </div>
        ))}
      </div>
    </div>
  );
};

export default StockMovement;
