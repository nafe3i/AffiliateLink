// Chaque push : build, tests, image. Sur main seulement : publication, déploiement, vérification.
// Une étape qui échoue arrête toutes les suivantes.
pipeline {
  agent any

  options {
    timestamps()
    disableConcurrentBuilds()
    timeout(time: 60, unit: 'MINUTES')
  }

  environment {
    IMAGE   = 'mohamednafi/affiliatelink'
    SERVEUR = 'amine@173.212.238.44'
    SITE    = 'https://amine.173-212-238-44.sslip.io'
  }

  stages {
    stage('Build') {
      steps {
        sh 'chmod +x mvnw && ./mvnw -B clean package -DskipTests'
        script {
          // La version de l'image est le commit : on sait toujours quel code tourne.
          env.TAG = sh(script: 'git rev-parse --short HEAD', returnStdout: true).trim()
        }
      }
    }

    stage('Tests') {
      steps {
        sh './mvnw -B verify'
      }
      post {
        always {
          junit 'target/surefire-reports/*.xml, target/failsafe-reports/TEST-*.xml'
          recordCoverage(tools: [[parser: 'JACOCO', pattern: 'target/site/jacoco/jacoco.xml']])
        }
      }
    }

    stage('Image') {
      steps {
        sh 'docker build -t "$IMAGE:$TAG" .'
      }
    }

    stage('Publication') {
      when { branch 'main' }
      steps {
        // Identifiants gardés dans Jenkins et masqués (****) dans les logs.
        withCredentials([usernamePassword(credentialsId: 'registre',
            usernameVariable: 'REG_USER', passwordVariable: 'REG_PASS')]) {
          sh '''
            echo "$REG_PASS" | docker login -u "$REG_USER" --password-stdin
            docker push "$IMAGE:$TAG"
            docker logout
          '''
        }
      }
    }

    stage('Deploiement') {
      when { branch 'main' }
      steps {
        withCredentials([sshUserPrivateKey(credentialsId: 'vps-ssh', keyFileVariable: 'CLE')]) {
          // deploy.sh remet l'ancienne version si la nouvelle ne devient pas healthy.
          sh '''
            OPTS="-i $CLE -o StrictHostKeyChecking=accept-new"
            scp $OPTS compose.yaml deploy/deploy.sh "$SERVEUR:affiliatelink/"
            ssh $OPTS "$SERVEUR" "bash affiliatelink/deploy.sh $TAG"
          '''
        }
      }
    }

    stage('Test de fumee') {
      when { branch 'main' }
      steps {
        // Vérifie le site comme un visiteur : DNS, HTTPS, proxy, application, base.
        sh 'curl --fail --silent --show-error --retry 10 --retry-delay 5 --retry-all-errors "$SITE/actuator/health"'
      }
    }
  }
}
