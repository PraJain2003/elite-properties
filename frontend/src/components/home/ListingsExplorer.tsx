import React, { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { motion } from 'framer-motion';
import { Search, SlidersHorizontal } from 'lucide-react';
import { PROPERTY_TYPES } from '@buildestate/contracts';
import PropertiesGrid from '../properties/PropertiesGrid';
import PaginationControls, { type PageMetadata } from '../common/PaginationControls';
import { propertiesAPI } from '../../services/api';
import type { Property } from '../../pages/PropertiesPage';

const BUDGETS: [number, string][] = [
  [500_000, '₹5 L'], [1_000_000, '₹10 L'], [2_500_000, '₹25 L'], [5_000_000, '₹50 L'],
  [10_000_000, '₹1 Cr'], [25_000_000, '₹2.5 Cr'], [50_000_000, '₹5 Cr'], [100_000_000, '₹10 Cr'],
];

const field = 'h-11 w-full rounded-xl border border-[#E2E8F0] bg-white px-3 font-manrope text-sm text-[#0B1F4B] focus:outline-none focus:border-[#1D4ED8] focus:ring-2 focus:ring-[#1D4ED8]/20 transition';

/** Compact search + live listings. All state lives in the URL so results are shareable and the back button works. */
const ListingsExplorer: React.FC = () => {
  const [params, setParams] = useSearchParams();
  const get = (k: string) => params.get(k) ?? '';
  const [form, setForm] = useState({
    location: get('location'), type: get('type'), availability: get('availability'),
    minPrice: get('minPrice'), maxPrice: get('maxPrice'), bedrooms: get('bedrooms'), bathrooms: get('bathrooms'),
  });
  const [properties, setProperties] = useState<Property[]>([]);
  const [pagination, setPagination] = useState<PageMetadata | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [retry, setRetry] = useState(0);

  // Keep the form in sync when the URL changes from outside (back button, nav links).
  const query = params.toString();
  useEffect(() => {
    setForm({
      location: get('location'), type: get('type'), availability: get('availability'),
      minPrice: get('minPrice'), maxPrice: get('maxPrice'), bedrooms: get('bedrooms'), bathrooms: get('bathrooms'),
    });
  }, [query]); // eslint-disable-line react-hooks/exhaustive-deps

  const sort = get('sort') || 'newest';
  const page = Number(get('page')) || 1;

  useEffect(() => {
    const controller = new AbortController();
    setLoading(true); setError(null);
    const p: Record<string, string | number | undefined> = { page, sort };
    for (const k of ['location', 'type', 'availability', 'minPrice', 'maxPrice', 'bedrooms', 'bathrooms']) {
      if (get(k)) p[k] = get(k);
    }
    propertiesAPI.getAll(p, controller.signal)
      .then(({ data }) => { if (!controller.signal.aborted) { setProperties(data.property); setPagination(data.pagination); } })
      .catch(() => { if (!controller.signal.aborted) setError('We could not load properties. Please check your connection and try again.'); })
      .finally(() => { if (!controller.signal.aborted) setLoading(false); });
    return () => controller.abort();
  }, [query, retry]); // eslint-disable-line react-hooks/exhaustive-deps

  const update = (patch: Record<string, string>) => {
    const next = new URLSearchParams(params);
    Object.entries(patch).forEach(([k, v]) => (v ? next.set(k, v) : next.delete(k)));
    if (!('page' in patch)) next.delete('page');
    setParams(next);
  };

  const budgetError = form.minPrice && form.maxPrice && Number(form.minPrice) > Number(form.maxPrice);
  const submit = (e: React.FormEvent) => {
    e.preventDefault();
    if (budgetError) return;
    update({ ...form, location: form.location.trim() });
  };
  const hasFilters = ['location', 'type', 'availability', 'minPrice', 'maxPrice', 'bedrooms', 'bathrooms'].some(get);

  return (
    <>
      <section aria-label="Search properties" className="bg-white border-b border-[#E2E8F0] shadow-sm">
        <form onSubmit={submit} className="max-w-[1280px] mx-auto px-6 py-4 grid grid-cols-2 md:grid-cols-4 xl:grid-cols-[2fr_1fr_1fr_1fr_1fr_auto] gap-3 items-end">
          <label className="col-span-2 md:col-span-4 xl:col-span-1 font-manrope text-xs font-semibold text-[#64748B]">
            Location
            <input className={`${field} mt-1`} placeholder="City or neighbourhood" value={form.location}
              onChange={e => setForm({ ...form, location: e.target.value })} />
          </label>
          <label className="font-manrope text-xs font-semibold text-[#64748B]">
            Buy / Rent
            <select className={`${field} mt-1`} value={form.availability} onChange={e => setForm({ ...form, availability: e.target.value })}>
              <option value="">Buy or Rent</option><option value="buy">Buy</option><option value="rent">Rent</option>
            </select>
          </label>
          <label className="font-manrope text-xs font-semibold text-[#64748B]">
            Property type
            <select className={`${field} mt-1`} value={form.type} onChange={e => setForm({ ...form, type: e.target.value })}>
              <option value="">All types</option>
              {PROPERTY_TYPES.map(t => <option key={t} value={t}>{t}</option>)}
            </select>
          </label>
          <label className="font-manrope text-xs font-semibold text-[#64748B]">
            Min budget
            <select className={`${field} mt-1`} value={form.minPrice} onChange={e => setForm({ ...form, minPrice: e.target.value })}>
              <option value="">No min</option>
              {BUDGETS.map(([v, l]) => <option key={v} value={v}>{l}</option>)}
            </select>
          </label>
          <label className="font-manrope text-xs font-semibold text-[#64748B]">
            Max budget
            <select className={`${field} mt-1 ${budgetError ? 'border-red-500' : ''}`} value={form.maxPrice} onChange={e => setForm({ ...form, maxPrice: e.target.value })}>
              <option value="">No max</option>
              {BUDGETS.map(([v, l]) => <option key={v} value={v}>{l}</option>)}
            </select>
          </label>
          <button type="submit" disabled={!!budgetError}
            className="col-span-2 md:col-span-4 xl:col-span-1 h-11 px-6 rounded-xl bg-[#1D4ED8] text-white font-manrope font-bold inline-flex items-center justify-center gap-2 hover:bg-[#1E40AF] disabled:opacity-50 active:scale-[0.98] transition">
            <Search className="w-4 h-4" aria-hidden /> Search
          </button>
          {budgetError && <p role="alert" className="col-span-full text-sm text-red-600 font-manrope">Min budget must be lower than max budget.</p>}
        </form>
      </section>

      <main id="main-content" className="max-w-[1280px] mx-auto">
        <div className="px-6 pt-6 flex flex-wrap items-center gap-3 justify-between">
          <h1 className="font-fraunces text-2xl font-semibold text-[#0B1F4B]">
            {get('availability') === 'rent' ? 'Properties for rent' : get('availability') === 'buy' ? 'Properties for sale' : 'Available properties'}
            {!loading && !error && pagination && <span className="ml-2 font-manrope text-sm font-normal text-[#64748B]">{pagination.totalProperties} found</span>}
          </h1>
          <div className="flex flex-wrap items-center gap-2">
            <SlidersHorizontal className="w-4 h-4 text-[#64748B]" aria-hidden />
            <select aria-label="Bedrooms" className={`${field} !w-auto !h-10`} value={get('bedrooms')} onChange={e => update({ bedrooms: e.target.value })}>
              <option value="">Any beds</option>{[1, 2, 3, 4, 5].map(n => <option key={n} value={n}>{n}+ beds</option>)}
            </select>
            <select aria-label="Bathrooms" className={`${field} !w-auto !h-10`} value={get('bathrooms')} onChange={e => update({ bathrooms: e.target.value })}>
              <option value="">Any baths</option>{[1, 2, 3, 4].map(n => <option key={n} value={n}>{n}+ baths</option>)}
            </select>
            <select aria-label="Sort properties" className={`${field} !w-auto !h-10`} value={sort} onChange={e => update({ sort: e.target.value === 'newest' ? '' : e.target.value })}>
              <option value="newest">Newest</option><option value="price-low">Price: Low to High</option><option value="price-high">Price: High to Low</option>
            </select>
            {hasFilters && <button onClick={() => setParams(new URLSearchParams())} className="h-10 px-3 font-manrope text-sm text-[#1D4ED8] hover:underline">Clear all</button>}
          </div>
        </div>

        {loading && (
          <div aria-busy="true" aria-label="Loading properties" className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4 gap-5 px-6 py-6">
            {Array.from({ length: 8 }).map((_, i) => <div key={i} className="h-[340px] rounded-2xl bg-white animate-pulse border border-[#E2E8F0]" />)}
          </div>
        )}
        {error && !loading && (
          <div role="alert" className="py-20 text-center">
            <p className="font-manrope text-[#374151] mb-4">{error}</p>
            <button onClick={() => setRetry(r => r + 1)} className="bg-[#1D4ED8] text-white font-manrope font-bold px-6 py-2.5 rounded-xl hover:bg-[#1E40AF]">Try again</button>
          </div>
        )}
        {!loading && !error && properties.length === 0 && (
          <motion.div initial={{ opacity: 0 }} animate={{ opacity: 1 }} className="py-20 text-center">
            <p className="font-fraunces text-xl text-[#0B1F4B] mb-2">No properties match your search</p>
            <p className="font-manrope text-sm text-[#64748B] mb-4">Try a different location or widen your budget.</p>
            <Link to="/" onClick={() => setParams(new URLSearchParams())} className="text-[#1D4ED8] font-manrope font-semibold hover:underline">Show all properties</Link>
          </motion.div>
        )}
        {!loading && !error && properties.length > 0 && <PropertiesGrid properties={properties} viewMode="grid" />}
        {!loading && !error && <PaginationControls pagination={pagination} onPageChange={n => update({ page: n > 1 ? String(n) : '' })} />}
      </main>
    </>
  );
};

export default ListingsExplorer;
