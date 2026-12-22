// Optional only. Regenerate the bundled offline data from Natural Earth
// GeoJSON using node tools/geodata.cjs ne_50m_land.geojson ne_50m_populated_places_simple.geojson
const fs=require('fs');
const data=i=>JSON.parse(fs.readFileSync(process.argv[i])).features;
const coast=[];
for(const {geometry:g} of data(2)){
  for(const polygon of (g.type==='Polygon'?[g.coordinates]:g.coordinates)){
    for(const ring of polygon){
      const pts=[];
      for(const [lon,lat] of ring){
        const x=Math.round(lon*10),y=Math.round(lat*10);
        if(pts.length<2||pts[pts.length-2]!==x||pts[pts.length-1]!==y)pts.push(x,y);
      }
      if(pts.length>6)coast.push(pts);
    }
  }
}
const lights=data(3).map(({properties:p})=>[Math.round(p.longitude*100),Math.round(p.latitude*100),p.rank_max]);
fs.writeFileSync('assets/earth.js','const coast='+JSON.stringify(coast)+';\nconst lights='+JSON.stringify(lights)+';\n');
