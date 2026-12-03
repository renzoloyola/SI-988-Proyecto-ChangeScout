targetScope = 'resourceGroup'

@description('Region disponible en la suscripcion Students para Container Apps.')
param location string = resourceGroup().location
param appName string = 'changescout'
param environmentName string = 'changescout-env'
@description('Imagen ya publicada, preferentemente fijada por digest sha256. No incluye secretos.')
param image string
@minLength(9)
param supabaseUrl string
@secure()
param apifyToken string
@secure()
param groqApiKey string
@description('Opcional: servidor de un registro privado existente.')
param registryServer string = ''
param registryUsername string = ''
@secure()
param registryPassword string = ''

var supabaseBase = endsWith(supabaseUrl, '/') ? substring(supabaseUrl, 0, length(supabaseUrl) - 1) : supabaseUrl

resource environment 'Microsoft.App/managedEnvironments@2025-07-01' = {
  name: environmentName
  location: location
  properties: {
    appLogsConfiguration: { destination: 'none' }
  }
}

resource app 'Microsoft.App/containerApps@2025-07-01' = {
  name: appName
  location: location
  properties: {
    managedEnvironmentId: environment.id
    configuration: {
      activeRevisionsMode: 'Single'
      ingress: {
        external: true
        allowInsecure: false
        targetPort: 8080
        transport: 'http'
      }
      secrets: concat([
        { name: 'apify-token', value: apifyToken }
        { name: 'groq-api-key', value: groqApiKey }
      ], empty(registryServer) ? [] : [{ name: 'registry-password', value: registryPassword }])
      registries: empty(registryServer) ? [] : [{
        server: registryServer
        username: registryUsername
        passwordSecretRef: 'registry-password'
      }]
    }
    template: {
      containers: [{
        name: 'backend'
        image: image
        resources: { cpu: json('0.5'), memory: '1Gi' }
        env: [
          { name: 'PORT', value: '8080' }
          { name: 'AUTH_REQUIRED', value: 'true' }
          { name: 'SUPABASE_ISSUER', value: '${supabaseBase}/auth/v1' }
          { name: 'SUPABASE_JWKS_URL', value: '${supabaseBase}/auth/v1/.well-known/jwks.json' }
          { name: 'SUPABASE_AUDIENCE', value: 'authenticated' }
          { name: 'APIFY_TOKEN', secretRef: 'apify-token' }
          { name: 'GROQ_API_KEY', secretRef: 'groq-api-key' }
          { name: 'GROQ_MODEL', value: 'openai/gpt-oss-20b' }
        ]
        probes: [
          { type: 'Startup', httpGet: { path: '/health', port: 8080 }, periodSeconds: 5, failureThreshold: 30 }
          { type: 'Liveness', httpGet: { path: '/health', port: 8080 }, periodSeconds: 30, failureThreshold: 3 }
          { type: 'Readiness', httpGet: { path: '/ready', port: 8080 }, periodSeconds: 10, failureThreshold: 3 }
        ]
      }]
      scale: {
        minReplicas: 0
        maxReplicas: 1
        rules: [{ name: 'http', http: { metadata: { concurrentRequests: '2' } } }]
      }
    }
  }
}

output backendUrl string = 'https://${app.properties.configuration.ingress.fqdn}/'
