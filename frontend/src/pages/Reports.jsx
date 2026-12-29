import React, { useEffect, useState } from 'react';
import axios from 'axios';
import { Bar, Doughnut, Line } from 'react-chartjs-2';
import {
  Chart as ChartJS,
  CategoryScale,
  LinearScale,
  BarElement,
  Title,
  Tooltip,
  Legend,
  ArcElement,
  PointElement,
  LineElement
} from 'chart.js';
import { ArrowUpRight, TrendingUp, BarChart4 } from 'lucide-react';

ChartJS.register(
  CategoryScale,
  LinearScale,
  BarElement,
  Title,
  Tooltip,
  Legend,
  ArcElement
  ,
  PointElement,
  LineElement
);

const Reports = () => {
  const [stats, setStats] = useState(null);
  const [loading, setLoading] = useState(true);
  const [prediction, setPrediction] = useState(null);
  const [suggestions, setSuggestions] = useState([]);
  const [movement, setMovement] = useState({ inward: {}, outward: {} });

  useEffect(() => {
    const fetchStats = async () => {
      try {
        const res = await axios.get('/api/reports/dashboard');
        setStats(res.data);
        const [predictionRes, suggestionRes, movementRes] = await Promise.all([
          axios.get('/api/analytics/stock-prediction'),
          axios.get('/api/analytics/reorder-suggestions'),
          axios.get('/api/analytics/stock-movement')
        ]);
        setPrediction(predictionRes.data);
        setSuggestions(suggestionRes.data);
        setMovement(movementRes.data);
      } catch (err) {
        console.error("Could not fetch reports dashboard stats:", err);
      } finally {
        setLoading(false);
      }
    };
    fetchStats();
  }, []);

  if (loading) {
    return (
      <div className="space-y-6 animate-pulse">
        <div className="h-10 bg-slate-900 rounded-xl w-48"></div>
        <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
          {[...Array(3)].map((_, i) => (
            <div key={i} className="h-24 bg-slate-900 rounded-3xl"></div>
          ))}
        </div>
        <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
          <div className="h-80 bg-slate-900 rounded-3xl"></div>
          <div className="h-80 bg-slate-900 rounded-3xl"></div>
        </div>
      </div>
    );
  }

  // Parse DB-sourced category stock values
  const categoryLabels = stats?.categoryStockValue ? Object.keys(stats.categoryStockValue) : [];
  const categoryData = stats?.categoryStockValue ? Object.values(stats.categoryStockValue) : [];

  const barData = {
    labels: categoryLabels.length > 0 ? categoryLabels : ['Electronics', 'Accessories', 'Offices'],
    datasets: [
      {
        label: 'Stock Value ($)',
        data: categoryData.length > 0 ? categoryData : [0, 0, 0],
        backgroundColor: 'rgba(14, 160, 234, 0.65)',
        borderColor: '#0ea0ea',
        borderWidth: 1,
        borderRadius: 8,
      },
    ],
  };

  // Parse DB-sourced warehouse distribution
  const warehouseLabels = stats?.warehouseStockDistribution ? Object.keys(stats.warehouseStockDistribution) : [];
  const warehouseData = stats?.warehouseStockDistribution ? Object.values(stats.warehouseStockDistribution) : [];

  const doughnutData = {
    labels: warehouseLabels.length > 0 ? warehouseLabels : ['No Sites'],
    datasets: [
      {
        label: 'Stock Distribution',
        data: warehouseData.length > 0 ? warehouseData : [0],
        backgroundColor: [
          'rgba(14, 160, 234, 0.7)',
          'rgba(99, 102, 241, 0.7)',
          'rgba(16, 185, 129, 0.7)',
        ],
        borderColor: [
          '#0ea0ea',
          '#6366f1',
          '#10b981',
        ],
        borderWidth: 1,
      },
    ],
  };

  const movementLabels = Array.from(new Set([
    ...Object.keys(movement.inward || {}),
    ...Object.keys(movement.outward || {})
  ])).sort();
  const movementData = {
    labels: movementLabels,
    datasets: [
      {
        label: 'Stock Inward',
        data: movementLabels.map(month => movement.inward?.[month] || 0),
        borderColor: '#10b981',
        backgroundColor: 'rgba(16, 185, 129, 0.15)',
        tension: 0.35,
        fill: true
      },
      {
        label: 'Stock Outward',
        data: movementLabels.map(month => movement.outward?.[month] || 0),
        borderColor: '#f59e0b',
        backgroundColor: 'rgba(245, 158, 11, 0.15)',
        tension: 0.35,
        fill: true
      }
    ]
  };

  const options = {
    responsive: true,
    plugins: {
      legend: {
        position: 'bottom',
        labels: {
          color: '#94a3b8',
          font: { family: 'Outfit' }
        }
      }
    },
    scales: {
      x: {
        grid: { color: 'rgba(255, 255, 255, 0.05)' },
        ticks: { color: '#94a3b8' }
      },
      y: {
        grid: { color: 'rgba(255, 255, 255, 0.05)' },
        ticks: { color: '#94a3b8' }
      }
    }
  };

  // Calculate estimated total catalog worth based on database inventory
  const totalStockWorth = categoryData.reduce((acc, curr) => acc + parseFloat(curr), 0);

  return (
    <div className="space-y-8">
      {/* Header */}
      <div>
        <h2 className="text-3xl font-extrabold text-white tracking-tight">Analytics & Reports</h2>
        <p className="text-slate-400 text-sm mt-1">Review visual summaries of catalog worth and inventory mapping.</p>
        <div className="flex gap-3 mt-4">
          {['pdf', 'excel', 'csv'].map(format => (
            <button key={format} onClick={() => window.open(`/api/reports/export/${format}`, '_blank')} className="px-4 py-2 bg-slate-900 border border-slate-800 text-brand-400 rounded-xl text-xs font-semibold uppercase">
              Export {format}
            </button>
          ))}
        </div>
      </div>

      {/* Overview Cards */}
      <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
        <div className="glass-card p-6 rounded-3xl border border-slate-800 flex items-center justify-between shadow-xl">
          <div>
            <span className="text-xs text-slate-400 font-semibold uppercase tracking-wider block">Estimated Inventory Worth</span>
            <span className="text-2xl font-bold text-white block mt-2">
              ${totalStockWorth.toLocaleString(undefined, { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
            </span>
          </div>
          <div className="p-3 bg-brand-500/10 rounded-2xl text-brand-400">
            <TrendingUp className="w-6 h-6" />
          </div>
        </div>

        <div className="glass-card p-6 rounded-3xl border border-slate-800 flex items-center justify-between shadow-xl">
          <div>
            <span className="text-xs text-slate-400 font-semibold uppercase tracking-wider block">Low Stock Items</span>
            <span className="text-2xl font-bold text-white block mt-2">{stats?.lowStockCount || 0}</span>
          </div>
          <div className="p-3 bg-emerald-500/10 rounded-2xl text-emerald-400">
            <ArrowUpRight className="w-6 h-6" />
          </div>
        </div>

        <div className="glass-card p-6 rounded-3xl border border-slate-800 flex items-center justify-between shadow-xl">
          <div>
            <span className="text-xs text-slate-400 font-semibold uppercase tracking-wider block">Pending Purchase Orders</span>
            <span className="text-2xl font-bold text-white block mt-2">{stats?.pendingPurchaseOrders || 0}</span>
          </div>
          <div className="p-3 bg-indigo-500/10 rounded-2xl text-indigo-400">
            <BarChart4 className="w-6 h-6" />
          </div>
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <div className="glass-card p-6 rounded-3xl border border-slate-800/80">
          <h3 className="font-bold text-white">Automatic Reorder Suggestions</h3>
          <div className="mt-4 space-y-3">
            {suggestions.map(item => (
              <div key={item.productId} className="flex justify-between border-b border-slate-800 pb-3">
                <span className="text-slate-300 text-sm">{item.productName}</span>
                <span className="text-brand-400 font-bold">{item.suggestedReorderQuantity} units</span>
              </div>
            ))}
            {suggestions.length === 0 && <p className="text-slate-500 text-sm">No replenishment suggestions.</p>}
          </div>
        </div>
        <div className="glass-card p-6 rounded-3xl border border-slate-800/80 shadow-xl space-y-6">
          <h3 className="font-bold text-white tracking-tight">Purchase Order Status</h3>
          <div className="max-w-[320px] mx-auto p-2">
            <Doughnut data={{
              labels: Object.keys(stats?.purchaseOrderStatusCounts || {}),
              datasets: [{
                label: 'Purchase Orders',
                data: Object.values(stats?.purchaseOrderStatusCounts || {}),
                backgroundColor: ['#0ea0ea', '#10b981', '#f59e0b', '#ef4444', '#6366f1', '#14b8a6', '#64748b'],
                borderWidth: 1
              }]
            }} options={{
              responsive: true,
              plugins: {
                legend: {
                  position: 'bottom',
                  labels: { color: '#94a3b8', font: { family: 'Outfit' } }
                }
              }
            }} />
          </div>
        </div>
        <div className="glass-card p-6 rounded-3xl border border-slate-800/80">
          <h3 className="font-bold text-white">Predicted Stock Demand</h3>
          <div className="mt-4 space-y-3">
            {prediction?.predictions?.map(item => (
              <div key={item.productId} className="flex justify-between border-b border-slate-800 pb-3">
                <span className="text-slate-300 text-sm">{item.productName}</span>
                <span className="text-emerald-400 font-bold">{item.status === 'AVAILABLE' ? `${item.predictedDemand} units` : 'Insufficient history'}</span>
              </div>
            ))}
          </div>
        </div>
      </div>

      <div className="glass-card p-6 rounded-3xl border border-slate-800/80 shadow-xl space-y-6">
        <h3 className="font-bold text-white tracking-tight">Monthly Stock Movement</h3>
        {movementLabels.length > 0 ? (
          <Line data={movementData} options={options} />
        ) : (
          <p className="text-slate-500 text-sm">No stock movement history is available yet.</p>
        )}
      </div>

      {/* Graph Panels */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <div className="glass-card p-6 rounded-3xl border border-slate-800/80 shadow-xl space-y-6">
          <h3 className="font-bold text-white tracking-tight">Catalog Value by Category</h3>
          <div className="p-2">
            <Bar data={barData} options={options} />
          </div>
        </div>

        <div className="glass-card p-6 rounded-3xl border border-slate-800/80 shadow-xl space-y-6">
          <h3 className="font-bold text-white tracking-tight">Stock Distribution by Site</h3>
          <div className="max-w-[320px] mx-auto p-2">
            <Doughnut data={doughnutData} options={{
              responsive: true,
              plugins: {
                legend: {
                  position: 'bottom',
                  labels: { color: '#94a3b8', font: { family: 'Outfit' } }
                }
              }
            }} />
          </div>
        </div>
      </div>
    </div>
  );
};

export default Reports;
