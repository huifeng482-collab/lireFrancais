package com.lecrit.frenchreader.data

import com.lecrit.frenchreader.model.Article
import com.lecrit.frenchreader.model.DifficultyLevel

object MockArticles {

    val articles: List<Article> = listOf(
        Article(
            id = "culture-pause-dejeuner",
            title = "La pause déjeuner, un rituel sacré au bureau",
            category = "CULTURE",
            difficulty = DifficultyLevel.B1,
            readingMinutes = 3,
            paragraphs = listOf(
                "En France, la pause de midi n'est pas un simple moment pour manger rapidement devant son ordinateur. Pour beaucoup de salariés, c'est un véritable rituel quotidien qui marque la séparation entre la matinée et l'après-midi.",
                "Dans les entreprises parisiennes comme en province, il est rare de voir quelqu'un avaler un sandwich en cinq minutes. On préfère fixer un rendez-vous avec des collègues à la cantine ou dans un petit bistrot du quartier. Même lorsque l'emploi du temps est chargé, tout le monde est d'accord sur un point : couper sa journée permet de mieux réfléchir ensuite.",
                "Cependant, les habitudes évoluent doucement. Avec le télétravail, les jeunes actifs adoptent parfois le « déjeuner sur le pouce », c'est-à-dire un repas léger pris en marchant ou dans un parc ensoleillé. Pourtant, la loi française continue de protéger ce temps de repos, et l'histoire sociale du pays explique pourquoi cet attachement reste si fort.",
                "D'ailleurs, beaucoup d'entreprises françaises proposent des « titres-restaurant », c'est-à-dire une carte ou un ticket qui aide les employés à payer leur repas du midi. Cet avantage social très populaire encourage chacun à quitter son bureau au moins quarante-cinq minutes pour profiter d'un vrai moment de détente.",
                "À l'étranger, ce rythme surprend parfois les nouveaux arrivants qui ont l'habitude de manger rapidement devant leur écran. Mais après quelques semaines, ils comprennent vite que cette pause conviviale n'est pas une perte de temps : elle rend l'équipe plus soudée et plus créative.",
                "Aujourd'hui encore, parler de gastronomie ou partager un café après le plat du jour renforce la confiance entre collègues. Peut-être que l'efficacité au travail dépend aussi de ces conversations informelles, loin des écrans et des courriels urgents."
            )
        ),
        Article(
            id = "tech-robot-sommelier",
            title = "Un robot sommelier dans les vignobles de Bordeaux",
            category = "TECH",
            difficulty = DifficultyLevel.B1,
            readingMinutes = 3,
            paragraphs = listOf(
                "Dans la région de Bordeaux, une jeune entreprise a conçu une machine étonnante pour aider les viticulteurs. Ce petit robot, qui s'appelle Bacchus, se déplace silencieusement entre les rangs de vigne dès le lever du soleil.",
                "Grâce à ses capteurs optiques et à son « nez électronique », il analyse l'humidité des feuilles ainsi que le taux de sucre dans chaque raisin. Le vigneron consulte ensuite ces données sur l'écran de sa tablette pour savoir exactement quand commencer les vendanges. Ce n'est pas de la science-fiction, mais une aide précieuse face au changement climatique.",
                "Certains producteurs traditionnels craignent qu'il remplace un jour le savoir-faire humain. Les ingénieurs répondent que la machine ne décide jamais seule : elle propose simplement des mesures précises au-delà de ce que l'œil humain peut observer au premier regard.",
                "Au fil des saisons, Bacchus recueille également des milliers de photos pour détecter très tôt les maladies de la vigne. Grâce à cette surveillance régulière, les viticulteurs utilisent beaucoup moins de produits chimiques et protègent mieux la nature autour de leurs parcelles.",
                "L'hiver dernier, plusieurs jeunes ingénieurs ont même collaboré avec des maîtres de chai pour améliorer l'intelligence du logiciel. Ensemble, ils souhaitent prouver qu'une technologie moderne peut servir la tradition agricole sans jamais remplacer le goût ni l'émotion d'un bon vin.",
                "Aujourd'hui, une vingtaine de domaines testent déjà cet outil innovant. Peut-être que demain, la dégustation d'un grand cru commencera par un simple coup d'œil sur un algorithme, sans jamais perdre la passion du terroir."
            )
        ),
        Article(
            id = "societe-cafes-sans-wifi",
            title = "Pourquoi les cafés sans Wi-Fi séduisent les jeunes",
            category = "SOCIÉTÉ",
            difficulty = DifficultyLevel.B1,
            readingMinutes = 3,
            paragraphs = listOf(
                "Pendant des années, installer une connexion gratuite était indispensable pour attirer les clients dans les cafés urbains. Pourtant, à Lyon comme à Nantes, plusieurs établissements choisissent désormais d'afficher un message clair à l'entrée : ici, pas de réseau.",
                "L'idée séduit particulièrement les étudiants et les jeunes travailleurs fatigués d'être connectés jusqu'à tard le soir. En entrant dans ces « zones sans écran », chacun range son téléphone et s'installe avec un roman, un carnet de notes ou simplement l'envie de discuter. Le week-end, il faut parfois arriver tôt pour trouver une table libre près de la fenêtre.",
                "Tout le monde n'est pas d'accord avec cette tendance, c'est-à-dire que certains freelances regrettent de ne plus pouvoir envoyer leurs dossiers urgents depuis leur table habituelle. Mais les propriétaires affirment que l'ambiance devient plus chaleureuse lorsque personne ne regarde une réunion en ligne.",
                "Dans certains quartiers animés, ces cafés organisent aussi des soirées de lecture ou des ateliers d'écriture sans téléphone. Les participants apprécient ce calme rare, loin des notifications incessantes et des messages professionnels qui envahissent souvent la vie privée.",
                "Pour les sociologues, le succès de ces adresses reflète une nouvelle manière d'habiter la ville. À l'heure où tout va très vite, offrir un espace pour rêver, lire un journal papier ou simplement regarder les passants devient presque un acte de résistance douce.",
                "L'histoire de ces lieux montre un besoin croissant de ralentir le rythme. Peut-être que la vraie modernité consiste simplement à retrouver le plaisir d'une conversation tranquille autour d'une tasse fumante."
            )
        )
    )

    fun getById(id: String): Article? = articles.firstOrNull { it.id == id }
}
