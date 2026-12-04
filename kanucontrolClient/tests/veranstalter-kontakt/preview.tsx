import {createRoot} from 'react-dom/client';
import {MemoryRouter} from 'react-router-dom';
import {ThemeProvider,CssBaseline,Box} from '@mui/material';
import {BackNavigationProvider} from '../../src/core/context/BackNavigationProvider';
import VeranstalterPage from '../../src/vermietung/pages/VeranstalterPage';
import theme from '../../src/core/theme/theme';
import keycloak from '../../src/core/auth/keycloak';
keycloak.updateToken=async()=>false;
createRoot(document.getElementById('root')!).render(<ThemeProvider theme={theme}><CssBaseline/><MemoryRouter><BackNavigationProvider><Box sx={{p:2}}><VeranstalterPage/></Box></BackNavigationProvider></MemoryRouter></ThemeProvider>);
