import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import App from './App.jsx';
import { ProveedorDemo } from './Demo.jsx';
import './estilos.css';

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <ProveedorDemo>
      <App />
    </ProveedorDemo>
  </StrictMode>,
);