import { startSaveMeasurement, activeSaveMeasurementId } from '../../src/core/diagnostics/saveMeasurement';
import apiClient from '../../src/core/api/client/apiClient';
import keycloak from '../../src/core/auth/keycloak';
keycloak.updateToken = async () => false;
const enabled = import.meta.env.VITE_KC_PERFORMANCE === 'true';
Object.assign(window, { perfEnabled: enabled, activePerf: activeSaveMeasurementId });
document.getElementById('root')!.innerHTML='<button>Measure save</button><output></output>';
document.querySelector('button')!.onclick=async()=>{
 const m=startSaveMeasurement();
 try {
  await m.phase('update',()=>apiClient.put('/veranstaltungen/42',{name:'SYNTHETIC'}));
  await m.phase('reloads',()=>Promise.all([apiClient.get('/veranstaltungen'),apiClient.get('/active-schema')]));
  m.finish(true); document.querySelector('output')!.textContent='done';
 } catch {m.finish(false);}
};
