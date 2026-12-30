import React from 'react';
import Navbar from '../components/common/Navbar';
import Footer from '../components/common/Footer';
import { useSEO } from '../hooks/useSEO';
import ListingsExplorer from '../components/home/ListingsExplorer';

const HomePage: React.FC = () => {
  useSEO({
    title: 'Elite Properties | Buy and Rent Premium Properties',
    description: 'Browse apartments, villas and houses for sale or rent. Search by city, type and budget with Elite Properties.',
    url: 'https://eliteproperties.vercel.app',
  });

  return (
    <div className="bg-[#F4F6FA] min-h-screen">
      <Navbar />
      <ListingsExplorer />
      <Footer />
    </div>
  );
};

export default HomePage;
