import React, { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Heart } from 'lucide-react';
import { toast } from 'sonner';
import { favouritesAPI } from '../../services/api';
import { useAuth } from '../../contexts/AuthContext';

// One shared copy of the signed-in user's saved ids, so every card on the page agrees.
let saved: Set<string> | null = null;
let loading: Promise<void> | null = null;
const listeners = new Set<() => void>();
const notify = () => listeners.forEach(l => l());

function load() {
  if (!loading) {
    loading = favouritesAPI.list()
      .then(({ data }) => { saved = new Set(data.properties.map(p => p._id)); notify(); })
      .catch(() => { saved = new Set(); })
      .finally(() => { loading = null; });
  }
  return loading;
}

/** Heart toggle. Signed-out visitors are sent to the login page. */
const FavouriteButton: React.FC<{ propertyId: string; className?: string }> = ({ propertyId, className = '' }) => {
  const { isAuthenticated } = useAuth();
  const navigate = useNavigate();
  const [, force] = useState(0);

  useEffect(() => {
    const l = () => force(n => n + 1);
    listeners.add(l);
    if (isAuthenticated && saved === null) void load();
    if (!isAuthenticated) saved = null;
    return () => { listeners.delete(l); };
  }, [isAuthenticated]);

  const active = !!saved?.has(propertyId);

  const toggle = async (e: React.MouseEvent) => {
    e.preventDefault();
    e.stopPropagation();
    if (!isAuthenticated) { navigate('/signin'); return; }
    const next = new Set(saved ?? []);
    try {
      if (active) { await favouritesAPI.remove(propertyId); next.delete(propertyId); }
      else { await favouritesAPI.add(propertyId); next.add(propertyId); toast.success('Saved to your favourites'); }
      saved = next;
      notify();
    } catch {
      toast.error('Could not update your favourites. Please try again.');
    }
  };

  return (
    <button type="button" onClick={toggle} aria-pressed={active} aria-label={active ? 'Remove from favourites' : 'Save to favourites'}
      className={`w-9 h-9 rounded-full bg-white/90 backdrop-blur flex items-center justify-center shadow hover:scale-110 transition ${className}`}>
      <Heart className={`w-4 h-4 ${active ? 'fill-[#1D4ED8] text-[#1D4ED8]' : 'text-[#0B1F4B]'}`} aria-hidden />
    </button>
  );
};

export default FavouriteButton;
