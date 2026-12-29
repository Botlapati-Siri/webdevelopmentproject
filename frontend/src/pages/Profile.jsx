import React, { useContext, useEffect, useState } from 'react';
import axios from 'axios';
import { AuthContext } from '../context/AuthContext';
import { User, Mail, Shield, Warehouse } from 'lucide-react';

const Profile = () => {
  const { user } = useContext(AuthContext);
  const [profile, setProfile] = useState(user);

  useEffect(() => {
    axios.get('/api/auth/profile')
      .then(response => setProfile(response.data))
      .catch(() => setProfile(user));
  }, [user]);

  return (
    <div className="space-y-6">
      <div>
        <h2 className="text-3xl font-extrabold text-white">Profile</h2>
        <p className="text-slate-400 text-sm mt-1">Your account and assigned warehouse.</p>
      </div>
      <div className="glass-card p-6 rounded-3xl border border-slate-800 max-w-xl space-y-5">
        <div className="flex items-center gap-4">
          <div className="w-14 h-14 rounded-2xl bg-brand-500/10 border border-brand-500/20 flex items-center justify-center">
            <User className="w-7 h-7 text-brand-400" />
          </div>
          <div>
            <h3 className="text-xl font-bold text-white">{profile?.username}</h3>
            <p className="text-slate-500 text-sm">IWMS account</p>
          </div>
        </div>
        <div className="grid gap-3">
          <div className="flex items-center gap-3 p-3 rounded-xl bg-slate-900 border border-slate-800">
            <Mail className="w-4 h-4 text-slate-500" /><span className="text-slate-300">{profile?.email || 'No email'}</span>
          </div>
          <div className="flex items-center gap-3 p-3 rounded-xl bg-slate-900 border border-slate-800">
            <Shield className="w-4 h-4 text-slate-500" /><span className="text-slate-300">{profile?.role || user?.role}</span>
          </div>
          <div className="flex items-center gap-3 p-3 rounded-xl bg-slate-900 border border-slate-800">
            <Warehouse className="w-4 h-4 text-slate-500" /><span className="text-slate-300">{profile?.warehouse?.name || user?.warehouseName || 'Global'}</span>
          </div>
        </div>
      </div>
    </div>
  );
};

export default Profile;
