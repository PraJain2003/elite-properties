import React, { useState } from 'react';
import { toast } from 'sonner';
import { Send } from 'lucide-react';
import { contactAPI } from '../../services/api';
import { useAuth } from '../../contexts/AuthContext';

/** "Contact the agent" form. Sends an enquiry linked to this property. */
const EnquiryCard: React.FC<{ propertyId: string; propertyName: string }> = ({ propertyId, propertyName }) => {
  const { user } = useAuth();
  const [form, setForm] = useState({ name: '', email: '', phone: '', message: `Hi, I am interested in "${propertyName}". Is it still available?` });
  const [sending, setSending] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [sent, setSent] = useState(false);

  const value = (k: 'name' | 'email') => form[k] || (k === 'name' ? user?.name : user?.email) || '';
  const input = 'w-full bg-white border border-[#E2E8F0] rounded-xl px-4 py-2.5 font-manrope text-sm text-[#0B1F4B] focus:outline-none focus:border-[#1D4ED8] focus:ring-2 focus:ring-[#1D4ED8]/20 transition';

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (sending) return;
    setSending(true);
    setError(null);
    try {
      await contactAPI.submit({ name: value('name'), email: value('email'), phone: form.phone, message: form.message, propertyId });
      setSent(true);
      toast.success('Enquiry sent', { description: 'The agent will contact you soon.' });
    } catch (err: any) {
      const msg = err.response?.data?.message || 'Could not send your enquiry. Please try again.';
      setError(msg);
      toast.error('Enquiry failed', { description: msg });
    } finally {
      setSending(false);
    }
  };

  return (
    <section aria-labelledby="enquiry-title" className="bg-white rounded-2xl border border-[#E2E8F0] shadow-sm p-6 mb-6">
      <h3 id="enquiry-title" className="font-fraunces text-xl font-semibold text-[#0B1F4B] mb-1">Contact the agent</h3>
      <p className="font-manrope text-sm text-[#64748B] mb-4">Ask a question about this property.</p>
      {sent ? (
        <p role="status" className="font-manrope text-sm text-green-700 bg-green-50 rounded-xl p-4">Thank you. Your enquiry has been sent.</p>
      ) : (
        <form onSubmit={submit} className="space-y-3">
          <input className={input} aria-label="Your name" placeholder="Your name" required maxLength={120} value={value('name')} onChange={e => setForm({ ...form, name: e.target.value })} />
          <input className={input} aria-label="Email" type="email" placeholder="Email" required value={value('email')} onChange={e => setForm({ ...form, email: e.target.value })} />
          <input className={input} aria-label="Phone (optional)" placeholder="Phone (optional)" value={form.phone} onChange={e => setForm({ ...form, phone: e.target.value })} />
          <textarea className={input} aria-label="Message" rows={4} required minLength={5} maxLength={2000} value={form.message} onChange={e => setForm({ ...form, message: e.target.value })} />
          {error && <p role="alert" className="text-sm text-red-600 font-manrope">{error}</p>}
          <button type="submit" disabled={sending} className="w-full h-11 rounded-xl bg-[#1D4ED8] hover:bg-[#1E40AF] text-white font-manrope font-bold inline-flex items-center justify-center gap-2 disabled:opacity-60 transition">
            <Send className="w-4 h-4" aria-hidden /> {sending ? 'Sending…' : 'Send enquiry'}
          </button>
        </form>
      )}
    </section>
  );
};

export default EnquiryCard;
