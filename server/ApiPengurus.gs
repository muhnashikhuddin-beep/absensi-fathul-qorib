// Ganti fungsi doGet(e) lama saja dengan seluruh isi file ini.
// Fungsi lain, termasuk doPost untuk admin, tetap dipertahankan.
function doGet(e) {
  const q = (e && e.parameter) || {};
  if (q.fq === '2') {
    let response;
    try {
      const a = JSON.parse(q.args || '[]');
      if (!Array.isArray(a)) throw Error('Argumen tidak valid.');
      let data;
      switch (q.method) {
        case 'getBootstrap':
          data = getBootstrap(String(a[0] || ''), a[1] === true, String(a[2] || ''), String(a[3] || ''));
          break;
        case 'getReport':
          data = getReport(String(a[0] || ''), String(a[1] || ''));
          break;
        case 'getProfile':
          if (!/^[a-f0-9]{32}$/.test(a[0])) throw Error('Profil tidak valid.');
          data = getProfile(a[0], String(a[1] || ''));
          break;
        default: throw Error('Metode tidak tersedia.');
      }
      response = {ok:true, data:data};
    } catch (err) {
      response = {ok:false, error:String(err).includes('FQ_REV_CHANGED') ?
        'FQ_REV_CHANGED' : 'Data belum tersedia. Periksa publikasi laporan.'};
    }
    return ContentService.createTextOutput(JSON.stringify(response)).setMimeType(ContentService.MimeType.JSON);
  }
  if (q.check === 'apk') {
    let ready = false;
    try { session_(); ready = true; } catch (err) {}
    return ContentService.createTextOutput(JSON.stringify({app:'fathul-qorib',viewer:ready})).setMimeType(ContentService.MimeType.JSON);
  }
  return HtmlService.createHtmlOutputFromFile('Index').addMetaTag('viewport','width=device-width, initial-scale=1').setTitle('Laporan Absensi Fathul Qorib');
}
