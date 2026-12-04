import {createRoot} from 'react-dom/client';
import {ThemeProvider, Accordion, AccordionSummary, AccordionDetails, TextField, Button, CssBaseline} from '@mui/material';
import {GlobalFormFeedback} from '../../src/core/components/common/FormFeedback';
import theme from '../../src/core/theme/theme';
createRoot(document.getElementById('root')!).render(<ThemeProvider theme={theme}><CssBaseline/><GlobalFormFeedback/><form onSubmit={e=>e.preventDefault()}>
 <Button type="submit" variant="contained">Speichern</Button>
 <div style={{height:1200}}>Formularinhalt</div>
 <Accordion><AccordionSummary>Weitere Angaben</AccordionSummary><AccordionDetails><TextField name="pflicht" label="Pflichtangabe" required/></AccordionDetails></Accordion>
</form></ThemeProvider>);
