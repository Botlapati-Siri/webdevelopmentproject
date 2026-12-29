import React, { useEffect, useState, useContext } from 'react';
import axios from 'axios';
import { AlertTriangle, PackagePlus } from 'lucide-react';
import { AuthContext } from '../context/AuthContext';

const LowStockAlerts = () => {
  const { user } = useContext(AuthContext);
  const [items, setItems] = useState([]);
  const [notifications, setNotifications] = useState([]);
  const [suggestions, setSuggestions] = useState([]);
  const [creatingPoFor, setCreatingPoFor] = useState(null);
  const [message, setMessage] = useState('');

  const load = async () => {
    const [inventoryRes, notificationRes, suggestionRes] = await Promise.all([
      axios.get('/api/inventory/low-stock'),
      axios.get('/api/notifications'),
      axios.get('/api/analytics/reorder-suggestions')
    ]);
    setItems(inventoryRes.data);
    setNotifications(notificationRes.data);
    setSuggestions(suggestionRes.data);
  };

  useEffect(() => { load(); }, []);

  const createPurchaseOrder = async (item) => {
    try {
      setCreatingPoFor(item.id);
      setMessage('');
      const suppliersRes = await axios.get('/api/suppliers');
      const supplier = suppliersRes.data.find(value => value.active !== false);
      if (!supplier) {
        throw new Error('Add a supplier before creating a purchase order.');
      }
      const suggestion = suggestions.find(value => value.productId === item.product.id);
      const quantity = suggestion?.suggestedReorderQuantity ?? Math.max(
        item.product.maximumStock - item.quantity,
        1
      );
      await axios.post('/api/orders/purchase', {
        supplierId: supplier.id,
        warehouseId: item.warehouse.id,
        items: [{ productId: item.product.id, quantity: Math.max(quantity, 1) }]
      });
      setMessage(`Purchase order created for ${item.product.name}.`);
      await load();
    } catch (error) {
      setMessage(error.response?.data?.message || error.message || 'Unable to create purchase order.');
    } finally {
      setCreatingPoFor(null);
    }
  };

  return (
    <div className="space-y-6">
      <div>
        <h2 className="text-3xl font-extrabold text-white">Low Stock Alerts</h2>
        <p className="text-slate-400 text-sm mt-1">Unresolved stock thresholds and reorder recommendations.</p>
      </div>
      <div className="glass-card rounded-3xl border border-slate-800 overflow-hidden">
        {message && (
          <p className="px-5 py-3 border-b border-slate-800 text-sm text-slate-300">{message}</p>
        )}
        {items.map(item => {
          const suggestion = suggestions.find(value => value.productId === item.product.id);
          return (
            <div key={item.id} className="p-5 border-b border-slate-800 flex items-center justify-between gap-4">
              <div className="flex items-center gap-3">
                <AlertTriangle className="w-5 h-5 text-amber-400" />
                <div>
                  <p className="text-white font-semibold">{item.product.name}</p>
                  <p className="text-slate-500 text-sm">{item.warehouse.name} - {item.quantity} available / minimum {item.reorderLevel}</p>
                </div>
              </div>
              <div className="flex items-center gap-4 text-right">
                <div>
                  <p className="text-xs text-slate-500">Suggested reorder</p>
                  <p className="text-brand-400 font-bold">{suggestion?.suggestedReorderQuantity ?? 0} units</p>
                </div>
                {(user?.role === 'ADMIN' || user?.role === 'WAREHOUSE_MANAGER') && (
                  <button
                    type="button"
                    onClick={() => createPurchaseOrder(item)}
                    disabled={creatingPoFor === item.id}
                    className="inline-flex items-center gap-2 px-3 py-2 rounded-xl bg-brand-600 hover:bg-brand-500 disabled:opacity-50 text-white text-sm font-semibold"
                  >
                    <PackagePlus className="w-4 h-4" />
                    {creatingPoFor === item.id ? 'Creating...' : 'Create PO'}
                  </button>
                )}
              </div>
            </div>
          );
        })}
        {items.length === 0 && (
          <p className="p-8 text-center text-slate-500">No low-stock products.</p>
        )}
      </div>
      {notifications.filter(value => !value.resolved).length > 0 && (
        <div className="text-xs text-amber-400">
          {notifications.filter(value => !value.resolved).length} unresolved notification(s)
        </div>
      )}
    </div>
  );
};

export default LowStockAlerts;
