import React from 'react';
import {createRoot} from 'react-dom/client';
import {ThemeProvider,createTheme,CssBaseline} from '@mui/material';
import PerformanceComparisonPage from '../../src/core/components/admin/performance/PerformanceComparisonPage';
import keycloak from '../../src/core/auth/keycloak';
keycloak.updateToken=async()=>false;
createRoot(document.getElementById('root')!).render(<ThemeProvider theme={createTheme()}><CssBaseline/><PerformanceComparisonPage/></ThemeProvider>);
