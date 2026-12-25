import { Miniflare } from "miniflare"; const dir=process.argv[2];
const mf=new Miniflare({port:8811,host:"127.0.0.1",modules:true,scriptPath:dir+"/worker.js",modulesRoot:dir,modulesRules:[{type:"ESModule",include:["**/*.js"]}],compatibilityDate:"2025-09-01",kvNamespaces:["SHARES"],durableObjects:{VAULT:{className:"Vault",useSQLite:true}}});await mf.ready;setTimeout(()=>process.exit(0),420000)
