/*
 * Studioai Extension for Krista
 * Copyright (C) 2025 Krista Software
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>. 
 */

package app.krista.extensions.ai.studio_ai.conversation_content;

import app.krista.extensions.ai.studio_ai.ConversationDefinitionDeserializer;
import app.krista.extensions.ai.studio_ai.dto.ConversationDefinition;
import app.krista.extensions.ai.studio_ai.service.LLMService;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@Disabled
class ConversationContentGeneratorTest {

    public final String conversation =
            """
                    {
                      "id" : {
                        "id" : "CD_84e2d672-ccab-45fd-b020-3c61d2b4112b"
                      },
                      "generationMeta" : {
                        "createdBy" : {
                          "id" : "wsContact_0678d81a-2c08-41f6-8fc7-1d722ff912b4"
                        },
                        "creatorName" : "deepak",
                        "creationTimestamp" : 1736934554153,
                        "updatedBy" : {
                          "id" : "wsContact_0678d81a-2c08-41f6-8fc7-1d722ff912b4"
                        },
                        "updaterName" : "deepak",
                        "updationTimestamp" : 1737033858753,
                        "dependencyUpdationTime" : 1737033858753
                      },
                      "title" : "Ask Krista AI 3.0.18-rc",
                      "description" : "12",
                      "mainStepId" : {
                        "id" : "CS_993a5b6c-c996-4122-a37c-45fd99764dd1"
                      },
                      "steps" : [ {
                        "id" : {
                          "id" : "CS_993a5b6c-c996-4122-a37c-45fd99764dd1"
                        },
                        "title" : "Person makes a request",
                        "branch" : [ "main" ],
                        "nextStepId" : {
                          "id" : "CS_81c3ec8d-e6cb-44ee-8779-5b3416edc7a0"
                        },
                        "type" : {
                          "id" : "CST_1010"
                        },
                        "branchingGroups" : { },
                        "variables" : [ ],
                        "attributes" : {
                          "messageTemplate" : {
                            "message" : "",
                            "translations" : {
                              "translations" : { }
                            }
                          },
                          "form" : {
                            "localId" : {
                              "id" : "FORM_ba15f714-7cb6-4fb0-825d-ec94aad99fd1"
                            },
                            "pages" : [ {
                              "title" : "Input",
                              "pageFields" : [ {
                                "localId" : {
                                  "id" : "FIELD_f491e41f-0ceb-4ea5-82b7-b837422e1d4e"
                                },
                                "label" : "Name",
                                "field" : {
                                  "fieldType" : {
                                    "logicalName" : "com.krista.fields.Text"
                                  },
                                  "attributes" : {
                                    "visualWidth" : "S",
                                    "trim" : true
                                  },
                                  "options" : {
                                    "required" : {
                                      "fieldType" : "Boolean",
                                      "value" : true
                                    },
                                    "nlpHints" : {
                                      "fieldType" : "TypedValue[]",
                                      "value" : [ ]
                                    }
                                  },
                                  "translations" : {
                                    "translations" : { }
                                  }
                                },
                                "readOnly" : false,
                                "hidden" : false,
                                "additionalNlpHints" : [ ],
                                "displayLabel" : "",
                                "translations" : {
                                  "translations" : { }
                                }
                              }, {
                                "localId" : {
                                  "id" : "FIELD_026e31d4-3268-4378-ad46-0640f2fbdd98"
                                },
                                "label" : "Number 1",
                                "field" : {
                                  "fieldType" : {
                                    "logicalName" : "com.krista.fields.Number"
                                  },
                                  "attributes" : {
                                    "visualWidth" : "S"
                                  },
                                  "options" : {
                                    "required" : {
                                      "fieldType" : "Boolean",
                                      "value" : true
                                    },
                                    "nlpHints" : {
                                      "fieldType" : "TypedValue[]",
                                      "value" : [ ]
                                    }
                                  },
                                  "translations" : {
                                    "translations" : { }
                                  }
                                },
                                "readOnly" : false,
                                "hidden" : false,
                                "additionalNlpHints" : [ ],
                                "displayLabel" : "",
                                "translations" : {
                                  "translations" : { }
                                }
                              } ],
                              "translations" : {
                                "translations" : { }
                              }
                            } ],
                            "visibilityRules" : [ {
                              "condition" : [ {
                                "expression" : "",
                                "yieldValue" : {
                                  "logicalName" : "Boolean"
                                },
                                "language" : "JavaScript",
                                "consumedVariables" : [ ]
                              } ],
                              "thenActions" : [ {
                                "action" : "SHOW_FIELD"
                              } ],
                              "elseActions" : [ {
                                "action" : "SHOW_FIELD"
                              } ]
                            } ],
                            "validationRules" : [ {
                              "condition" : [ {
                                "expression" : "",
                                "yieldValue" : {
                                  "logicalName" : "Boolean"
                                },
                                "language" : "JavaScript",
                                "consumedVariables" : [ ]
                              } ],
                              "thenActions" : [ {
                                "severity" : "ERROR"
                              } ]
                            } ],
                            "roleMatrix" : { },
                            "readOnly" : false,
                            "nlpHints" : [ ]
                          },
                          "skipStepIfValuesAvailable" : false
                        },
                        "translations" : {
                          "translations" : { }
                        },
                        "manageInfoConfig" : {
                          "preProcessingItems" : [ ],
                          "postProcessingItems" : [ ]
                        }
                      }, {
                        "id" : {
                          "id" : "CS_81c3ec8d-e6cb-44ee-8779-5b3416edc7a0"
                        },
                        "title" : "Ask Krista AI",
                        "branch" : [ "main" ],
                        "nextStepId" : {
                          "id" : "CS_51f0ac44-3563-428e-9414-9af10ed822e9"
                        },
                        "type" : {
                          "id" : "CST_1120"
                        },
                        "branchingGroups" : {
                          "paths" : {
                            "Low confidence" : {
                              "id" : "CS_9e24661d-d807-4f7b-b7d8-e161ad75f9f4"
                            },
                            "Moderate confidence" : {
                              "id" : "CS_4c73ceb2-ece2-4b78-8de2-c904c7446b89"
                            }
                          }
                        },
                        "variables" : [ ],
                        "attributes" : {
                          "predictionName" : "Prediction Output1",
                          "predictionType" : "ANOMALY",
                          "predictionField" : {
                            "fieldType" : {
                              "logicalName" : "com.krista.fields.Switch"
                            },
                            "attributes" : { },
                            "options" : {
                              "required" : {
                                "fieldType" : "Boolean",
                                "value" : false
                              },
                              "nlpHints" : {
                                "fieldType" : "TypedValue[]",
                                "value" : [ ]
                              }
                            },
                            "translations" : {
                              "translations" : { }
                            }
                          },
                          "inputVariables" : [ {
                            "parts" : [ "current", "Name" ]
                          } ],
                          "lowThreshold" : 44,
                          "highThreshold" : 83,
                          "anomalousField" : {
                            "parts" : [ "current", "Number 1" ]
                          },
                          "mlEngineId" : "krista_ml__1736934554037",
                          "mlEngineStatus" : "READY"
                        },
                        "translations" : {
                          "translations" : { }
                        },
                        "manageInfoConfig" : {
                          "preProcessingItems" : [ ],
                          "postProcessingItems" : [ ]
                        }
                      }, {
                        "id" : {
                          "id" : "CS_9e24661d-d807-4f7b-b7d8-e161ad75f9f4"
                        },
                        "title" : "Inform a Person",
                        "branch" : [ "main", "Low confidence" ],
                        "type" : {
                          "id" : "CST_1030"
                        },
                        "branchingGroups" : { },
                        "variables" : [ ],
                        "attributes" : {
                          "messageTemplate" : {
                            "message" : "<messageTemplate>AV - LOW</messageTemplate>",
                            "translations" : {
                              "translations" : { }
                            }
                          },
                          "form" : {
                            "localId" : {
                              "id" : "FORM_3354cf9e-9b24-441e-88d0-28bb20259c3d"
                            },
                            "pages" : [ {
                              "title" : "Input",
                              "pageFields" : [ ],
                              "translations" : {
                                "translations" : { }
                              }
                            } ],
                            "visibilityRules" : [ {
                              "condition" : [ {
                                "expression" : "",
                                "yieldValue" : {
                                  "logicalName" : "Boolean"
                                },
                                "language" : "JavaScript",
                                "consumedVariables" : [ ]
                              } ],
                              "thenActions" : [ {
                                "action" : "SHOW_FIELD"
                              } ],
                              "elseActions" : [ {
                                "action" : "SHOW_FIELD"
                              } ]
                            } ],
                            "validationRules" : [ {
                              "condition" : [ {
                                "expression" : "",
                                "yieldValue" : {
                                  "logicalName" : "Boolean"
                                },
                                "language" : "JavaScript",
                                "consumedVariables" : [ ]
                              } ],
                              "thenActions" : [ {
                                "severity" : "ERROR"
                              } ]
                            } ],
                            "roleMatrix" : { },
                            "readOnly" : false,
                            "nlpHints" : [ ]
                          },
                          "userToInform" : {
                            "parts" : [ "env", "active user" ]
                          },
                          "usersToInform" : {
                            "env.active user" : {
                              "logicalName" : "com.krista.net.model.workspace.Account"
                            }
                          },
                          "targetAudience" : [ {
                            "people" : [ ],
                            "peopleVars" : {
                              "env.active user" : {
                                "logicalName" : "com.krista.net.model.workspace.Account"
                              }
                            },
                            "roles" : [ ],
                            "roleVars" : { },
                            "topics" : [ ],
                            "topicVars" : { },
                            "sendToConversationTimeline" : true
                          }, {
                            "people" : [ ],
                            "peopleVars" : {
                              "env.active user" : {
                                "logicalName" : "com.krista.net.model.workspace.Account"
                              }
                            },
                            "roles" : [ ],
                            "roleVars" : { },
                            "topics" : [ ],
                            "topicVars" : { },
                            "sendToConversationTimeline" : false
                          } ],
                          "postToChannels" : [ ],
                          "postToChannelsVars" : { },
                          "visibleToRoles" : [ ],
                          "visibleToRolesVars" : { }
                        },
                        "translations" : {
                          "translations" : { }
                        },
                        "manageInfoConfig" : {
                          "preProcessingItems" : [ ],
                          "postProcessingItems" : [ ]
                        }
                      }, {
                        "id" : {
                          "id" : "CS_4c73ceb2-ece2-4b78-8de2-c904c7446b89"
                        },
                        "title" : "Inform a Person",
                        "branch" : [ "main", "Moderate confidence" ],
                        "type" : {
                          "id" : "CST_1030"
                        },
                        "branchingGroups" : { },
                        "variables" : [ ],
                        "attributes" : {
                          "messageTemplate" : {
                            "message" : "<messageTemplate>AV - MODERATE</messageTemplate>",
                            "translations" : {
                              "translations" : { }
                            }
                          },
                          "form" : {
                            "localId" : {
                              "id" : "FORM_c38f0d8a-3446-4e9e-a470-d7fc43c9b126"
                            },
                            "pages" : [ {
                              "title" : "Input",
                              "pageFields" : [ ],
                              "translations" : {
                                "translations" : { }
                              }
                            } ],
                            "visibilityRules" : [ {
                              "condition" : [ {
                                "expression" : "",
                                "yieldValue" : {
                                  "logicalName" : "Boolean"
                                },
                                "language" : "JavaScript",
                                "consumedVariables" : [ ]
                              } ],
                              "thenActions" : [ {
                                "action" : "SHOW_FIELD"
                              } ],
                              "elseActions" : [ {
                                "action" : "SHOW_FIELD"
                              } ]
                            } ],
                            "validationRules" : [ {
                              "condition" : [ {
                                "expression" : "",
                                "yieldValue" : {
                                  "logicalName" : "Boolean"
                                },
                                "language" : "JavaScript",
                                "consumedVariables" : [ ]
                              } ],
                              "thenActions" : [ {
                                "severity" : "ERROR"
                              } ]
                            } ],
                            "roleMatrix" : { },
                            "readOnly" : false,
                            "nlpHints" : [ ]
                          },
                          "userToInform" : {
                            "parts" : [ "env", "active user" ]
                          },
                          "usersToInform" : {
                            "env.active user" : {
                              "logicalName" : "com.krista.net.model.workspace.Account"
                            }
                          },
                          "targetAudience" : [ {
                            "people" : [ ],
                            "peopleVars" : {
                              "env.active user" : {
                                "logicalName" : "com.krista.net.model.workspace.Account"
                              }
                            },
                            "roles" : [ ],
                            "roleVars" : { },
                            "topics" : [ ],
                            "topicVars" : { },
                            "sendToConversationTimeline" : true
                          }, {
                            "people" : [ ],
                            "peopleVars" : {
                              "env.active user" : {
                                "logicalName" : "com.krista.net.model.workspace.Account"
                              }
                            },
                            "roles" : [ ],
                            "roleVars" : { },
                            "topics" : [ ],
                            "topicVars" : { },
                            "sendToConversationTimeline" : false
                          } ],
                          "postToChannels" : [ ],
                          "postToChannelsVars" : { },
                          "visibleToRoles" : [ ],
                          "visibleToRolesVars" : { }
                        },
                        "translations" : {
                          "translations" : { }
                        },
                        "manageInfoConfig" : {
                          "preProcessingItems" : [ ],
                          "postProcessingItems" : [ ]
                        }
                      }, {
                        "id" : {
                          "id" : "CS_51f0ac44-3563-428e-9414-9af10ed822e9"
                        },
                        "title" : "Inform a Person",
                        "branch" : [ "main" ],
                        "nextStepId" : {
                          "id" : "CS_9526b356-90e1-480d-a186-4a5d585cbe88"
                        },
                        "type" : {
                          "id" : "CST_1030"
                        },
                        "branchingGroups" : { },
                        "variables" : [ ],
                        "attributes" : {
                          "messageTemplate" : {
                            "message" : "<messageTemplate>AV - FINAL</messageTemplate>",
                            "translations" : {
                              "translations" : { }
                            }
                          },
                          "form" : {
                            "localId" : {
                              "id" : "FORM_6771886f-1771-483d-99d4-e94cb3e4dd09"
                            },
                            "pages" : [ {
                              "title" : "Input",
                              "pageFields" : [ {
                                "localId" : {
                                  "id" : "FIELD_2d595b6c-d7b0-41c4-aabb-372eed4376f5"
                                },
                                "label" : "Prediction Output1",
                                "field" : {
                                  "fieldType" : {
                                    "logicalName" : "com.krista.fields.Switch"
                                  },
                                  "attributes" : {
                                    "visualWidth" : "S"
                                  },
                                  "options" : {
                                    "required" : {
                                      "fieldType" : "Boolean",
                                      "value" : true
                                    },
                                    "defaultValue" : {
                                      "fieldType" : "Expression",
                                      "value" : {
                                        "expression" : "vars.inScope(\\"current\\").get(\\"Prediction Output1\\")",
                                        "yieldValue" : {
                                          "logicalName" : "Boolean"
                                        },
                                        "language" : "JavaScript",
                                        "consumedVariables" : [ ]
                                      }
                                    },
                                    "nlpHints" : {
                                      "fieldType" : "TypedValue[]",
                                      "value" : [ ]
                                    }
                                  },
                                  "translations" : {
                                    "translations" : { }
                                  }
                                },
                                "defaultValue" : {
                                  "expression" : "vars.inScope(\\"current\\").get(\\"Prediction Output1\\")",
                                  "yieldValue" : {
                                    "logicalName" : "Boolean"
                                  },
                                  "language" : "JavaScript",
                                  "consumedVariables" : [ ]
                                },
                                "readOnly" : false,
                                "hidden" : false,
                                "additionalNlpHints" : [ ],
                                "displayLabel" : "",
                                "translations" : {
                                  "translations" : { }
                                }
                              }, {
                                "localId" : {
                                  "id" : "FIELD_2ea1fab4-ecac-481f-a76a-73b41c6ee7b1"
                                },
                                "label" : "Prediction Output1 Confidence Score",
                                "field" : {
                                  "fieldType" : {
                                    "logicalName" : "com.krista.fields.Number"
                                  },
                                  "attributes" : {
                                    "visualWidth" : "S"
                                  },
                                  "options" : {
                                    "required" : {
                                      "fieldType" : "Boolean",
                                      "value" : true
                                    },
                                    "defaultValue" : {
                                      "fieldType" : "Expression",
                                      "value" : {
                                        "expression" : "vars.inScope(\\"current\\").get(\\"Prediction Output1 Confidence Score\\")",
                                        "yieldValue" : {
                                          "logicalName" : "Double"
                                        },
                                        "language" : "JavaScript",
                                        "consumedVariables" : [ ]
                                      }
                                    },
                                    "nlpHints" : {
                                      "fieldType" : "TypedValue[]",
                                      "value" : [ ]
                                    }
                                  },
                                  "translations" : {
                                    "translations" : { }
                                  }
                                },
                                "defaultValue" : {
                                  "expression" : "vars.inScope(\\"current\\").get(\\"Prediction Output1 Confidence Score\\")",
                                  "yieldValue" : {
                                    "logicalName" : "Double"
                                  },
                                  "language" : "JavaScript",
                                  "consumedVariables" : [ ]
                                },
                                "readOnly" : false,
                                "hidden" : false,
                                "additionalNlpHints" : [ ],
                                "displayLabel" : "",
                                "translations" : {
                                  "translations" : { }
                                }
                              } ],
                              "translations" : {
                                "translations" : { }
                              }
                            } ],
                            "visibilityRules" : [ {
                              "condition" : [ {
                                "expression" : "",
                                "yieldValue" : {
                                  "logicalName" : "Boolean"
                                },
                                "language" : "JavaScript",
                                "consumedVariables" : [ ]
                              } ],
                              "thenActions" : [ {
                                "action" : "SHOW_FIELD"
                              } ],
                              "elseActions" : [ {
                                "action" : "SHOW_FIELD"
                              } ]
                            } ],
                            "validationRules" : [ {
                              "condition" : [ {
                                "expression" : "",
                                "yieldValue" : {
                                  "logicalName" : "Boolean"
                                },
                                "language" : "JavaScript",
                                "consumedVariables" : [ ]
                              } ],
                              "thenActions" : [ {
                                "severity" : "ERROR"
                              } ]
                            } ],
                            "roleMatrix" : { },
                            "readOnly" : false,
                            "nlpHints" : [ ]
                          },
                          "userToInform" : {
                            "parts" : [ "env", "active user" ]
                          },
                          "usersToInform" : {
                            "env.active user" : {
                              "logicalName" : "com.krista.net.model.workspace.Account"
                            }
                          },
                          "targetAudience" : [ {
                            "people" : [ ],
                            "peopleVars" : {
                              "env.active user" : {
                                "logicalName" : "com.krista.net.model.workspace.Account"
                              }
                            },
                            "roles" : [ ],
                            "roleVars" : { },
                            "topics" : [ ],
                            "topicVars" : { },
                            "sendToConversationTimeline" : true
                          }, {
                            "people" : [ ],
                            "peopleVars" : {
                              "env.active user" : {
                                "logicalName" : "com.krista.net.model.workspace.Account"
                              }
                            },
                            "roles" : [ ],
                            "roleVars" : { },
                            "topics" : [ ],
                            "topicVars" : { },
                            "sendToConversationTimeline" : false
                          } ],
                          "postToChannels" : [ ],
                          "postToChannelsVars" : { },
                          "visibleToRoles" : [ ],
                          "visibleToRolesVars" : { }
                        },
                        "translations" : {
                          "translations" : { }
                        },
                        "manageInfoConfig" : {
                          "preProcessingItems" : [ ],
                          "postProcessingItems" : [ ]
                        }
                      }, {
                        "id" : {
                          "id" : "CS_9526b356-90e1-480d-a186-4a5d585cbe88"
                        },
                        "title" : "Ask Krista AI",
                        "branch" : [ "main" ],
                        "nextStepId" : {
                          "id" : "CS_6722edf5-604b-4b02-b8cb-a3782ef79e7e"
                        },
                        "type" : {
                          "id" : "CST_1120"
                        },
                        "branchingGroups" : {
                          "paths" : {
                            "Low confidence" : {
                              "id" : "CS_290cfe12-bca9-4ea2-a7e1-3c5c36a2f757"
                            },
                            "Moderate confidence" : {
                              "id" : "CS_78f800de-2bc7-4ab2-97e6-6bdcba9c4dd5"
                            }
                          }
                        },
                        "variables" : [ ],
                        "attributes" : {
                          "predictionName" : "Prediction Output 2",
                          "predictionType" : "PICK_ONE",
                          "predictionField" : {
                            "fieldType" : {
                              "logicalName" : "com.krista.fields.PickOne"
                            },
                            "attributes" : {
                              "options" : [ "Choice 1", "Choice 2" ]
                            },
                            "options" : {
                              "required" : {
                                "fieldType" : "Boolean",
                                "value" : false
                              },
                              "nlpHints" : {
                                "fieldType" : "TypedValue[]",
                                "value" : [ ]
                              }
                            },
                            "translations" : {
                              "translations" : { }
                            }
                          },
                          "inputVariables" : [ {
                            "parts" : [ "current", "Number 1" ]
                          } ],
                          "lowThreshold" : 50,
                          "highThreshold" : 74,
                          "mlEngineId" : "krista_ml__1736934554079",
                          "mlEngineStatus" : "READY"
                        },
                        "translations" : {
                          "translations" : { }
                        },
                        "manageInfoConfig" : {
                          "preProcessingItems" : [ ],
                          "postProcessingItems" : [ ]
                        }
                      }, {
                        "id" : {
                          "id" : "CS_290cfe12-bca9-4ea2-a7e1-3c5c36a2f757"
                        },
                        "title" : "Inform a Person",
                        "branch" : [ "main", "Low confidence" ],
                        "type" : {
                          "id" : "CST_1030"
                        },
                        "branchingGroups" : { },
                        "variables" : [ ],
                        "attributes" : {
                          "messageTemplate" : {
                            "message" : "<messageTemplate>PICK - LOW</messageTemplate>",
                            "translations" : {
                              "translations" : { }
                            }
                          },
                          "form" : {
                            "localId" : {
                              "id" : "FORM_b07ba07b-fce4-45cc-8c06-af79ccdf484d"
                            },
                            "pages" : [ {
                              "title" : "Input",
                              "pageFields" : [ ],
                              "translations" : {
                                "translations" : { }
                              }
                            } ],
                            "visibilityRules" : [ {
                              "condition" : [ {
                                "expression" : "",
                                "yieldValue" : {
                                  "logicalName" : "Boolean"
                                },
                                "language" : "JavaScript",
                                "consumedVariables" : [ ]
                              } ],
                              "thenActions" : [ {
                                "action" : "SHOW_FIELD"
                              } ],
                              "elseActions" : [ {
                                "action" : "SHOW_FIELD"
                              } ]
                            } ],
                            "validationRules" : [ {
                              "condition" : [ {
                                "expression" : "",
                                "yieldValue" : {
                                  "logicalName" : "Boolean"
                                },
                                "language" : "JavaScript",
                                "consumedVariables" : [ ]
                              } ],
                              "thenActions" : [ {
                                "severity" : "ERROR"
                              } ]
                            } ],
                            "roleMatrix" : { },
                            "readOnly" : false,
                            "nlpHints" : [ ]
                          },
                          "userToInform" : {
                            "parts" : [ "env", "active user" ]
                          },
                          "usersToInform" : {
                            "env.active user" : {
                              "logicalName" : "com.krista.net.model.workspace.Account"
                            }
                          },
                          "targetAudience" : [ {
                            "people" : [ ],
                            "peopleVars" : {
                              "env.active user" : {
                                "logicalName" : "com.krista.net.model.workspace.Account"
                              }
                            },
                            "roles" : [ ],
                            "roleVars" : { },
                            "topics" : [ ],
                            "topicVars" : { },
                            "sendToConversationTimeline" : true
                          }, {
                            "people" : [ ],
                            "peopleVars" : {
                              "env.active user" : {
                                "logicalName" : "com.krista.net.model.workspace.Account"
                              }
                            },
                            "roles" : [ ],
                            "roleVars" : { },
                            "topics" : [ ],
                            "topicVars" : { },
                            "sendToConversationTimeline" : false
                          } ],
                          "postToChannels" : [ ],
                          "postToChannelsVars" : { },
                          "visibleToRoles" : [ ],
                          "visibleToRolesVars" : { }
                        },
                        "translations" : {
                          "translations" : { }
                        },
                        "manageInfoConfig" : {
                          "preProcessingItems" : [ ],
                          "postProcessingItems" : [ ]
                        }
                      }, {
                        "id" : {
                          "id" : "CS_78f800de-2bc7-4ab2-97e6-6bdcba9c4dd5"
                        },
                        "title" : "Inform a Person",
                        "branch" : [ "main", "Moderate confidence" ],
                        "type" : {
                          "id" : "CST_1030"
                        },
                        "branchingGroups" : { },
                        "variables" : [ ],
                        "attributes" : {
                          "messageTemplate" : {
                            "message" : "<messageTemplate>PICK - MODERATE</messageTemplate>",
                            "translations" : {
                              "translations" : { }
                            }
                          },
                          "form" : {
                            "localId" : {
                              "id" : "FORM_c4865c15-f96b-49e9-9d30-92129a44c658"
                            },
                            "pages" : [ {
                              "title" : "Input",
                              "pageFields" : [ ],
                              "translations" : {
                                "translations" : { }
                              }
                            } ],
                            "visibilityRules" : [ {
                              "condition" : [ {
                                "expression" : "",
                                "yieldValue" : {
                                  "logicalName" : "Boolean"
                                },
                                "language" : "JavaScript",
                                "consumedVariables" : [ ]
                              } ],
                              "thenActions" : [ {
                                "action" : "SHOW_FIELD"
                              } ],
                              "elseActions" : [ {
                                "action" : "SHOW_FIELD"
                              } ]
                            } ],
                            "validationRules" : [ {
                              "condition" : [ {
                                "expression" : "",
                                "yieldValue" : {
                                  "logicalName" : "Boolean"
                                },
                                "language" : "JavaScript",
                                "consumedVariables" : [ ]
                              } ],
                              "thenActions" : [ {
                                "severity" : "ERROR"
                              } ]
                            } ],
                            "roleMatrix" : { },
                            "readOnly" : false,
                            "nlpHints" : [ ]
                          },
                          "userToInform" : {
                            "parts" : [ "env", "active user" ]
                          },
                          "usersToInform" : {
                            "env.active user" : {
                              "logicalName" : "com.krista.net.model.workspace.Account"
                            }
                          },
                          "targetAudience" : [ {
                            "people" : [ ],
                            "peopleVars" : {
                              "env.active user" : {
                                "logicalName" : "com.krista.net.model.workspace.Account"
                              }
                            },
                            "roles" : [ ],
                            "roleVars" : { },
                            "topics" : [ ],
                            "topicVars" : { },
                            "sendToConversationTimeline" : true
                          }, {
                            "people" : [ ],
                            "peopleVars" : {
                              "env.active user" : {
                                "logicalName" : "com.krista.net.model.workspace.Account"
                              }
                            },
                            "roles" : [ ],
                            "roleVars" : { },
                            "topics" : [ ],
                            "topicVars" : { },
                            "sendToConversationTimeline" : false
                          } ],
                          "postToChannels" : [ ],
                          "postToChannelsVars" : { },
                          "visibleToRoles" : [ ],
                          "visibleToRolesVars" : { }
                        },
                        "translations" : {
                          "translations" : { }
                        },
                        "manageInfoConfig" : {
                          "preProcessingItems" : [ ],
                          "postProcessingItems" : [ ]
                        }
                      }, {
                        "id" : {
                          "id" : "CS_6722edf5-604b-4b02-b8cb-a3782ef79e7e"
                        },
                        "title" : "Inform a Person",
                        "branch" : [ "main" ],
                        "nextStepId" : {
                          "id" : "CS_83c17937-ff6a-4846-bef0-f653926d1f34"
                        },
                        "type" : {
                          "id" : "CST_1030"
                        },
                        "branchingGroups" : { },
                        "variables" : [ ],
                        "attributes" : {
                          "messageTemplate" : {
                            "message" : "<messageTemplate>PICK - FINAL</messageTemplate>",
                            "translations" : {
                              "translations" : { }
                            }
                          },
                          "form" : {
                            "localId" : {
                              "id" : "FORM_17d9caee-0010-4a90-8c79-e4b561caabb8"
                            },
                            "pages" : [ {
                              "title" : "Input",
                              "pageFields" : [ {
                                "localId" : {
                                  "id" : "FIELD_fc16cf40-5b6d-41e0-afb9-e92e012fc34b"
                                },
                                "label" : "Prediction Output 2",
                                "field" : {
                                  "fieldType" : {
                                    "logicalName" : "com.krista.fields.Text"
                                  },
                                  "attributes" : {
                                    "visualWidth" : "S",
                                    "trim" : true
                                  },
                                  "options" : {
                                    "required" : {
                                      "fieldType" : "Boolean",
                                      "value" : true
                                    },
                                    "defaultValue" : {
                                      "fieldType" : "Expression",
                                      "value" : {
                                        "expression" : "vars.inScope(\\"current\\").get(\\"Prediction Output 2\\")",
                                        "yieldValue" : {
                                          "logicalName" : "Text"
                                        },
                                        "language" : "JavaScript",
                                        "consumedVariables" : [ ]
                                      }
                                    },
                                    "nlpHints" : {
                                      "fieldType" : "TypedValue[]",
                                      "value" : [ ]
                                    }
                                  },
                                  "translations" : {
                                    "translations" : { }
                                  }
                                },
                                "defaultValue" : {
                                  "expression" : "vars.inScope(\\"current\\").get(\\"Prediction Output 2\\")",
                                  "yieldValue" : {
                                    "logicalName" : "Text"
                                  },
                                  "language" : "JavaScript",
                                  "consumedVariables" : [ ]
                                },
                                "readOnly" : false,
                                "hidden" : false,
                                "additionalNlpHints" : [ ],
                                "displayLabel" : "",
                                "translations" : {
                                  "translations" : { }
                                }
                              }, {
                                "localId" : {
                                  "id" : "FIELD_bd8c926c-ebee-4a32-8154-7c28558127cd"
                                },
                                "label" : "Prediction Output 2 Confidence Score",
                                "field" : {
                                  "fieldType" : {
                                    "logicalName" : "com.krista.fields.Number"
                                  },
                                  "attributes" : {
                                    "visualWidth" : "S"
                                  },
                                  "options" : {
                                    "required" : {
                                      "fieldType" : "Boolean",
                                      "value" : true
                                    },
                                    "defaultValue" : {
                                      "fieldType" : "Expression",
                                      "value" : {
                                        "expression" : "vars.inScope(\\"current\\").get(\\"Prediction Output 2 Confidence Score\\")",
                                        "yieldValue" : {
                                          "logicalName" : "Double"
                                        },
                                        "language" : "JavaScript",
                                        "consumedVariables" : [ ]
                                      }
                                    },
                                    "nlpHints" : {
                                      "fieldType" : "TypedValue[]",
                                      "value" : [ ]
                                    }
                                  },
                                  "translations" : {
                                    "translations" : { }
                                  }
                                },
                                "defaultValue" : {
                                  "expression" : "vars.inScope(\\"current\\").get(\\"Prediction Output 2 Confidence Score\\")",
                                  "yieldValue" : {
                                    "logicalName" : "Double"
                                  },
                                  "language" : "JavaScript",
                                  "consumedVariables" : [ ]
                                },
                                "readOnly" : false,
                                "hidden" : false,
                                "additionalNlpHints" : [ ],
                                "displayLabel" : "",
                                "translations" : {
                                  "translations" : { }
                                }
                              } ],
                              "translations" : {
                                "translations" : { }
                              }
                            } ],
                            "visibilityRules" : [ {
                              "condition" : [ {
                                "expression" : "",
                                "yieldValue" : {
                                  "logicalName" : "Boolean"
                                },
                                "language" : "JavaScript",
                                "consumedVariables" : [ ]
                              } ],
                              "thenActions" : [ {
                                "action" : "SHOW_FIELD"
                              } ],
                              "elseActions" : [ {
                                "action" : "SHOW_FIELD"
                              } ]
                            } ],
                            "validationRules" : [ {
                              "condition" : [ {
                                "expression" : "",
                                "yieldValue" : {
                                  "logicalName" : "Boolean"
                                },
                                "language" : "JavaScript",
                                "consumedVariables" : [ ]
                              } ],
                              "thenActions" : [ {
                                "severity" : "ERROR"
                              } ]
                            } ],
                            "roleMatrix" : { },
                            "readOnly" : false,
                            "nlpHints" : [ ]
                          },
                          "userToInform" : {
                            "parts" : [ "env", "active user" ]
                          },
                          "usersToInform" : {
                            "env.active user" : {
                              "logicalName" : "com.krista.net.model.workspace.Account"
                            }
                          },
                          "targetAudience" : [ {
                            "people" : [ ],
                            "peopleVars" : {
                              "env.active user" : {
                                "logicalName" : "com.krista.net.model.workspace.Account"
                              }
                            },
                            "roles" : [ ],
                            "roleVars" : { },
                            "topics" : [ ],
                            "topicVars" : { },
                            "sendToConversationTimeline" : true
                          }, {
                            "people" : [ ],
                            "peopleVars" : {
                              "env.active user" : {
                                "logicalName" : "com.krista.net.model.workspace.Account"
                              }
                            },
                            "roles" : [ ],
                            "roleVars" : { },
                            "topics" : [ ],
                            "topicVars" : { },
                            "sendToConversationTimeline" : false
                          } ],
                          "postToChannels" : [ ],
                          "postToChannelsVars" : { },
                          "visibleToRoles" : [ ],
                          "visibleToRolesVars" : { }
                        },
                        "translations" : {
                          "translations" : { }
                        },
                        "manageInfoConfig" : {
                          "preProcessingItems" : [ ],
                          "postProcessingItems" : [ ]
                        }
                      }, {
                        "id" : {
                          "id" : "CS_83c17937-ff6a-4846-bef0-f653926d1f34"
                        },
                        "title" : "Ask Krista AI",
                        "branch" : [ "main" ],
                        "nextStepId" : {
                          "id" : "CS_7166c2e3-8b0f-4e0f-a98d-7c7925e473e6"
                        },
                        "type" : {
                          "id" : "CST_1120"
                        },
                        "branchingGroups" : {
                          "paths" : {
                            "Low confidence" : {
                              "id" : "CS_935ac008-5bac-4083-ab22-a89a98efa510"
                            },
                            "Moderate confidence" : {
                              "id" : "CS_2855dd95-4c71-4638-8947-3067dea58c96"
                            }
                          }
                        },
                        "variables" : [ ],
                        "attributes" : {
                          "predictionName" : "Prediction Output 3",
                          "predictionType" : "NUMBER",
                          "predictionField" : {
                            "fieldType" : {
                              "logicalName" : "com.krista.fields.Number"
                            },
                            "attributes" : { },
                            "options" : {
                              "required" : {
                                "fieldType" : "Boolean",
                                "value" : false
                              },
                              "nlpHints" : {
                                "fieldType" : "TypedValue[]",
                                "value" : [ ]
                              }
                            },
                            "translations" : {
                              "translations" : { }
                            }
                          },
                          "inputVariables" : [ {
                            "parts" : [ "current", "Number 1" ]
                          } ],
                          "lowThreshold" : 28,
                          "highThreshold" : 83,
                          "mlEngineId" : "krista_ml__1736934554132",
                          "mlEngineStatus" : "READY"
                        },
                        "translations" : {
                          "translations" : { }
                        },
                        "manageInfoConfig" : {
                          "preProcessingItems" : [ ],
                          "postProcessingItems" : [ ]
                        }
                      }, {
                        "id" : {
                          "id" : "CS_935ac008-5bac-4083-ab22-a89a98efa510"
                        },
                        "title" : "Inform a Person",
                        "branch" : [ "main", "Low confidence" ],
                        "type" : {
                          "id" : "CST_1030"
                        },
                        "branchingGroups" : { },
                        "variables" : [ ],
                        "attributes" : {
                          "messageTemplate" : {
                            "message" : "<messageTemplate>CAL - LOW</messageTemplate>",
                            "translations" : {
                              "translations" : { }
                            }
                          },
                          "form" : {
                            "localId" : {
                              "id" : "FORM_e38f5de8-f3d4-4fff-81e3-1406b6c9fdde"
                            },
                            "pages" : [ {
                              "title" : "Input",
                              "pageFields" : [ ],
                              "translations" : {
                                "translations" : { }
                              }
                            } ],
                            "visibilityRules" : [ {
                              "condition" : [ {
                                "expression" : "",
                                "yieldValue" : {
                                  "logicalName" : "Boolean"
                                },
                                "language" : "JavaScript",
                                "consumedVariables" : [ ]
                              } ],
                              "thenActions" : [ {
                                "action" : "SHOW_FIELD"
                              } ],
                              "elseActions" : [ {
                                "action" : "SHOW_FIELD"
                              } ]
                            } ],
                            "validationRules" : [ {
                              "condition" : [ {
                                "expression" : "",
                                "yieldValue" : {
                                  "logicalName" : "Boolean"
                                },
                                "language" : "JavaScript",
                                "consumedVariables" : [ ]
                              } ],
                              "thenActions" : [ {
                                "severity" : "ERROR"
                              } ]
                            } ],
                            "roleMatrix" : { },
                            "readOnly" : false,
                            "nlpHints" : [ ]
                          },
                          "userToInform" : {
                            "parts" : [ "env", "active user" ]
                          },
                          "usersToInform" : {
                            "env.active user" : {
                              "logicalName" : "com.krista.net.model.workspace.Account"
                            }
                          },
                          "targetAudience" : [ {
                            "people" : [ ],
                            "peopleVars" : {
                              "env.active user" : {
                                "logicalName" : "com.krista.net.model.workspace.Account"
                              }
                            },
                            "roles" : [ ],
                            "roleVars" : { },
                            "topics" : [ ],
                            "topicVars" : { },
                            "sendToConversationTimeline" : true
                          }, {
                            "people" : [ ],
                            "peopleVars" : {
                              "env.active user" : {
                                "logicalName" : "com.krista.net.model.workspace.Account"
                              }
                            },
                            "roles" : [ ],
                            "roleVars" : { },
                            "topics" : [ ],
                            "topicVars" : { },
                            "sendToConversationTimeline" : false
                          } ],
                          "postToChannels" : [ ],
                          "postToChannelsVars" : { },
                          "visibleToRoles" : [ ],
                          "visibleToRolesVars" : { }
                        },
                        "translations" : {
                          "translations" : { }
                        },
                        "manageInfoConfig" : {
                          "preProcessingItems" : [ ],
                          "postProcessingItems" : [ ]
                        }
                      }, {
                        "id" : {
                          "id" : "CS_2855dd95-4c71-4638-8947-3067dea58c96"
                        },
                        "title" : "Inform a Person",
                        "branch" : [ "main", "Moderate confidence" ],
                        "type" : {
                          "id" : "CST_1030"
                        },
                        "branchingGroups" : { },
                        "variables" : [ ],
                        "attributes" : {
                          "messageTemplate" : {
                            "message" : "<messageTemplate>CAL - MODERATE</messageTemplate>",
                            "translations" : {
                              "translations" : { }
                            }
                          },
                          "form" : {
                            "localId" : {
                              "id" : "FORM_7429ad18-3ff4-4e84-b806-771f399b4558"
                            },
                            "pages" : [ {
                              "title" : "Input",
                              "pageFields" : [ ],
                              "translations" : {
                                "translations" : { }
                              }
                            } ],
                            "visibilityRules" : [ {
                              "condition" : [ {
                                "expression" : "",
                                "yieldValue" : {
                                  "logicalName" : "Boolean"
                                },
                                "language" : "JavaScript",
                                "consumedVariables" : [ ]
                              } ],
                              "thenActions" : [ {
                                "action" : "SHOW_FIELD"
                              } ],
                              "elseActions" : [ {
                                "action" : "SHOW_FIELD"
                              } ]
                            } ],
                            "validationRules" : [ {
                              "condition" : [ {
                                "expression" : "",
                                "yieldValue" : {
                                  "logicalName" : "Boolean"
                                },
                                "language" : "JavaScript",
                                "consumedVariables" : [ ]
                              } ],
                              "thenActions" : [ {
                                "severity" : "ERROR"
                              } ]
                            } ],
                            "roleMatrix" : { },
                            "readOnly" : false,
                            "nlpHints" : [ ]
                          },
                          "userToInform" : {
                            "parts" : [ "env", "active user" ]
                          },
                          "usersToInform" : {
                            "env.active user" : {
                              "logicalName" : "com.krista.net.model.workspace.Account"
                            }
                          },
                          "targetAudience" : [ {
                            "people" : [ ],
                            "peopleVars" : {
                              "env.active user" : {
                                "logicalName" : "com.krista.net.model.workspace.Account"
                              }
                            },
                            "roles" : [ ],
                            "roleVars" : { },
                            "topics" : [ ],
                            "topicVars" : { },
                            "sendToConversationTimeline" : true
                          }, {
                            "people" : [ ],
                            "peopleVars" : {
                              "env.active user" : {
                                "logicalName" : "com.krista.net.model.workspace.Account"
                              }
                            },
                            "roles" : [ ],
                            "roleVars" : { },
                            "topics" : [ ],
                            "topicVars" : { },
                            "sendToConversationTimeline" : false
                          } ],
                          "postToChannels" : [ ],
                          "postToChannelsVars" : { },
                          "visibleToRoles" : [ ],
                          "visibleToRolesVars" : { }
                        },
                        "translations" : {
                          "translations" : { }
                        },
                        "manageInfoConfig" : {
                          "preProcessingItems" : [ ],
                          "postProcessingItems" : [ ]
                        }
                      }, {
                        "id" : {
                          "id" : "CS_7166c2e3-8b0f-4e0f-a98d-7c7925e473e6"
                        },
                        "title" : "Inform a Person",
                        "branch" : [ "main" ],
                        "nextStepId" : {
                          "id" : "CS_b7a40803-764d-49f9-b1c2-07e060437dc0"
                        },
                        "type" : {
                          "id" : "CST_1030"
                        },
                        "branchingGroups" : { },
                        "variables" : [ ],
                        "attributes" : {
                          "messageTemplate" : {
                            "message" : "<messageTemplate>CAL - FINAL</messageTemplate>",
                            "translations" : {
                              "translations" : { }
                            }
                          },
                          "form" : {
                            "localId" : {
                              "id" : "FORM_7fbc3fe9-3e3c-4b03-842c-f104a3047680"
                            },
                            "pages" : [ {
                              "title" : "Input",
                              "pageFields" : [ {
                                "localId" : {
                                  "id" : "FIELD_e05f244b-bc9b-4527-9c21-46e3459debfa"
                                },
                                "label" : "Prediction Output 3",
                                "field" : {
                                  "fieldType" : {
                                    "logicalName" : "com.krista.fields.Number"
                                  },
                                  "attributes" : {
                                    "visualWidth" : "S"
                                  },
                                  "options" : {
                                    "required" : {
                                      "fieldType" : "Boolean",
                                      "value" : true
                                    },
                                    "defaultValue" : {
                                      "fieldType" : "Expression",
                                      "value" : {
                                        "expression" : "vars.inScope(\\"current\\").get(\\"Prediction Output 3\\")",
                                        "yieldValue" : {
                                          "logicalName" : "Double"
                                        },
                                        "language" : "JavaScript",
                                        "consumedVariables" : [ ]
                                      }
                                    },
                                    "nlpHints" : {
                                      "fieldType" : "TypedValue[]",
                                      "value" : [ ]
                                    }
                                  },
                                  "translations" : {
                                    "translations" : { }
                                  }
                                },
                                "defaultValue" : {
                                  "expression" : "vars.inScope(\\"current\\").get(\\"Prediction Output 3\\")",
                                  "yieldValue" : {
                                    "logicalName" : "Double"
                                  },
                                  "language" : "JavaScript",
                                  "consumedVariables" : [ ]
                                },
                                "readOnly" : false,
                                "hidden" : false,
                                "additionalNlpHints" : [ ],
                                "displayLabel" : "",
                                "translations" : {
                                  "translations" : { }
                                }
                              }, {
                                "localId" : {
                                  "id" : "FIELD_fe35af61-1c99-403d-9f20-f076c081df03"
                                },
                                "label" : "Prediction Output 3 Confidence Score",
                                "field" : {
                                  "fieldType" : {
                                    "logicalName" : "com.krista.fields.Number"
                                  },
                                  "attributes" : {
                                    "visualWidth" : "S"
                                  },
                                  "options" : {
                                    "required" : {
                                      "fieldType" : "Boolean",
                                      "value" : true
                                    },
                                    "defaultValue" : {
                                      "fieldType" : "Expression",
                                      "value" : {
                                        "expression" : "vars.inScope(\\"current\\").get(\\"Prediction Output 3 Confidence Score\\")",
                                        "yieldValue" : {
                                          "logicalName" : "Double"
                                        },
                                        "language" : "JavaScript",
                                        "consumedVariables" : [ ]
                                      }
                                    },
                                    "nlpHints" : {
                                      "fieldType" : "TypedValue[]",
                                      "value" : [ ]
                                    }
                                  },
                                  "translations" : {
                                    "translations" : { }
                                  }
                                },
                                "defaultValue" : {
                                  "expression" : "vars.inScope(\\"current\\").get(\\"Prediction Output 3 Confidence Score\\")",
                                  "yieldValue" : {
                                    "logicalName" : "Double"
                                  },
                                  "language" : "JavaScript",
                                  "consumedVariables" : [ ]
                                },
                                "readOnly" : false,
                                "hidden" : false,
                                "additionalNlpHints" : [ ],
                                "displayLabel" : "",
                                "translations" : {
                                  "translations" : { }
                                }
                              } ],
                              "translations" : {
                                "translations" : { }
                              }
                            } ],
                            "visibilityRules" : [ {
                              "condition" : [ {
                                "expression" : "",
                                "yieldValue" : {
                                  "logicalName" : "Boolean"
                                },
                                "language" : "JavaScript",
                                "consumedVariables" : [ ]
                              } ],
                              "thenActions" : [ {
                                "action" : "SHOW_FIELD"
                              } ],
                              "elseActions" : [ {
                                "action" : "SHOW_FIELD"
                              } ]
                            } ],
                            "validationRules" : [ {
                              "condition" : [ {
                                "expression" : "",
                                "yieldValue" : {
                                  "logicalName" : "Boolean"
                                },
                                "language" : "JavaScript",
                                "consumedVariables" : [ ]
                              } ],
                              "thenActions" : [ {
                                "severity" : "ERROR"
                              } ]
                            } ],
                            "roleMatrix" : { },
                            "readOnly" : false,
                            "nlpHints" : [ ]
                          },
                          "userToInform" : {
                            "parts" : [ "env", "active user" ]
                          },
                          "usersToInform" : {
                            "env.active user" : {
                              "logicalName" : "com.krista.net.model.workspace.Account"
                            }
                          },
                          "targetAudience" : [ {
                            "people" : [ ],
                            "peopleVars" : {
                              "env.active user" : {
                                "logicalName" : "com.krista.net.model.workspace.Account"
                              }
                            },
                            "roles" : [ ],
                            "roleVars" : { },
                            "topics" : [ ],
                            "topicVars" : { },
                            "sendToConversationTimeline" : true
                          }, {
                            "people" : [ ],
                            "peopleVars" : {
                              "env.active user" : {
                                "logicalName" : "com.krista.net.model.workspace.Account"
                              }
                            },
                            "roles" : [ ],
                            "roleVars" : { },
                            "topics" : [ ],
                            "topicVars" : { },
                            "sendToConversationTimeline" : false
                          } ],
                          "postToChannels" : [ ],
                          "postToChannelsVars" : { },
                          "visibleToRoles" : [ ],
                          "visibleToRolesVars" : { }
                        },
                        "translations" : {
                          "translations" : { }
                        },
                        "manageInfoConfig" : {
                          "preProcessingItems" : [ ],
                          "postProcessingItems" : [ ]
                        }
                      }, {
                        "id" : {
                          "id" : "CS_b7a40803-764d-49f9-b1c2-07e060437dc0"
                        },
                        "title" : "End Conversation",
                        "branch" : [ "main" ],
                        "type" : {
                          "id" : "CST_1080"
                        },
                        "branchingGroups" : { },
                        "variables" : [ ],
                        "attributes" : {
                          "messageTemplate" : {
                            "message" : "",
                            "translations" : {
                              "translations" : { }
                            }
                          },
                          "terminateConversation" : true
                        },
                        "translations" : {
                          "translations" : { }
                        },
                        "manageInfoConfig" : {
                          "preProcessingItems" : [ ],
                          "postProcessingItems" : [ ]
                        }
                      } ],
                      "roleMatrix" : {
                        "Role:defnRole_b166bb31-ecff-4f0f-b1c4-0bedaf32976a" : [ "CHANNEL_VIEW", "CHANNEL_AUTHOR", "CHANNEL_DEPLOY" ],
                        "Role:defnRole_22057420-5c40-421c-9f00-13b483b4159f" : [ "CONVERSATION_VIEW", "CONVERSATION_AUTHOR", "CONVERSATION_DEPLOY" ],
                        "Role:defnRole_4aa21e01-9f6e-4a3b-b118-8ec8f2f31c3a" : [ "CONVERSATION_VIEW", "CONVERSATION_AUTHOR", "CONVERSATION_DEPLOY" ],
                        "Role:defnRole_6e69d85a-362c-4ad7-8035-c52962dbbdca" : [ "CONVERSATION_VIEW", "CONVERSATION_AUTHOR", "CONVERSATION_DEPLOY" ],
                        "Role:defnRole_d81d9706-3228-4139-903b-7561c23a043a" : [ "CONVERSATION_VIEW", "CONVERSATION_AUTHOR", "CONVERSATION_DEPLOY" ]
                      },
                      "nlpHints" : [ {
                        "valueType" : {
                          "logicalName" : "com.krista.net.nlp.Synonyms"
                        },
                        "value" : [ "as" ]
                      } ],
                      "sharedContextMeta" : {
                        "forgotOtherConversationsInfo" : false,
                        "sharedVariables" : [ ],
                        "sharedVariablesMap" : { }
                      },
                      "approvedLanguages" : [ ],
                      "translations" : {
                        "translations" : { }
                      },
                      "camSpecVersion" : "3.1.2",
                      "conversationDependency" : {
                        "version" : "3",
                        "conversationId" : {
                          "id" : "CD_84e2d672-ccab-45fd-b020-3c61d2b4112b"
                        },
                        "locations" : { },
                        "invokers" : { },
                        "entities" : { },
                        "requests" : { },
                        "roles" : { },
                        "people" : { },
                        "conversations" : { },
                        "aiModels" : {
                          "krista_ml__1736759495769" : {
                            "mlEngineId" : "krista_ml__1736759495769",
                            "stepTitle" : "Ask Krista AI",
                            "predictionName" : "Prediction Output1",
                            "reference" : {
                              "stepId" : {
                                "id" : "CS_81c3ec8d-e6cb-44ee-8779-5b3416edc7a0"
                              },
                              "referenceId" : "CS_81c3ec8d-e6cb-44ee-8779-5b3416edc7a0",
                              "isManaged" : false
                            }
                          },
                          "krista_ml__1736759495835" : {
                            "mlEngineId" : "krista_ml__1736759495835",
                            "stepTitle" : "Ask Krista AI",
                            "predictionName" : "Prediction Output 3",
                            "reference" : {
                              "stepId" : {
                                "id" : "CS_83c17937-ff6a-4846-bef0-f653926d1f34"
                              },
                              "referenceId" : "CS_83c17937-ff6a-4846-bef0-f653926d1f34",
                              "isManaged" : false
                            }
                          },
                          "krista_ml__1736934554079" : {
                            "mlEngineId" : "krista_ml__1736934554079",
                            "stepTitle" : "Ask Krista AI",
                            "predictionName" : "Prediction Output 2",
                            "reference" : {
                              "stepId" : {
                                "id" : "CS_9526b356-90e1-480d-a186-4a5d585cbe88"
                              },
                              "referenceId" : "CS_9526b356-90e1-480d-a186-4a5d585cbe88",
                              "isManaged" : false
                            }
                          }
                        },
                        "files" : { }
                      }
                    }""";

    private final Gson gson = new GsonBuilder()
            .registerTypeAdapter(ConversationDefinition.class, new ConversationDefinitionDeserializer())
            .create();

    private ConversationContentGenerator generator;
    private ConversationDefinition conversationDefinition;

    @Mock
    private LLMService llmService;

    @BeforeEach
    void setUp() {
        // Initialize mocks
        MockitoAnnotations.openMocks(this);

        // Parse the conversation JSON
        conversationDefinition = gson.fromJson(conversation, ConversationDefinition.class);

        // Setup options
        Map<String, Object> options = new HashMap<>();
        options.put("roles", new HashMap<String, String>());
        options.put("people", new HashMap<String, String>());
        options.put("conversationName", "Test Conversation");
        options.put("conversationDescription", "Test Description");

        // Create the generator with mocked LLMService
        generator = new ConversationContentGenerator(
                conversationDefinition,
                options,
                llmService,
                gson
        );
    }

    @Test
    void generateConversationDescription_ShouldReturnAIRelatedDescription() {
        // Arrange
        String mockDescription = "AI-powered conversation for anomaly detection and prediction analysis";
        when(llmService.getAnswerFromLLM(anyList(), anyString()))
                .thenReturn(mockDescription);

        // Act
        String description = generator.generateConversationDescription();

        // Assert
        assertNotNull(description);
        assertFalse(description.isEmpty(), "Description should not be empty");

        // The conversation is about AI predictions, so the description should reflect that
        assertTrue(
                description.toLowerCase().contains("ai") ||
                        description.toLowerCase().contains("prediction") ||
                        description.toLowerCase().contains("analyze"),
                "Description should mention AI or predictions"
        );
    }

    @Test
    void generateConversationIcon_ShouldReturnAIRelatedIcon() {
        // Arrange
        String mockIconUrl = "https://example.com/ai-icon.png";
        when(llmService.generateImageFromLLM(anyString()))
                .thenReturn(mockIconUrl);

        // Act
        String icon = generator.generateConversationIcon();

        // Assert
        assertNotNull(icon);
        assertFalse(icon.isEmpty(), "Icon should not be empty");
        assertEquals(mockIconUrl, icon, "Icon URL should match the mocked value");
    }

    @Test
    void getPromptForConversationDescription() {
        // Arrange - Create a separate options map with required keys for this test
        Map<String, Object> testOptions = new HashMap<>();
        testOptions.put("roles", new HashMap<String, String>());
        testOptions.put("people", new HashMap<String, String>());
        testOptions.put("conversationName", "Test Conversation");
        testOptions.put("conversationDescription", "Test Description");

        // Create generator with null llmService since this method doesn't use it
        ConversationContentGenerator realGenerator = new ConversationContentGenerator(
                conversationDefinition,
                testOptions,
                null,
                gson
        );

        // Act
        String prompt = realGenerator.getSystemPromptForDescriptionAndTitle();

        // Assert
        assertNotNull(prompt);
        assertFalse(prompt.isEmpty(), "Prompt should not be empty");

        // Check for key elements in the prompt
        assertTrue(prompt.contains("Person Make A Request") || prompt.contains("Person makes a request"),
                "Should contain the first step");
        assertTrue(prompt.contains("Ask Krista AI"), "Should contain AI steps");
        assertTrue(prompt.contains("predictionType"), "Should include prediction type");
        assertTrue(prompt.contains("Inform A Person") || prompt.contains("Inform a Person"),
                "Should contain inform steps");
        assertTrue(prompt.contains("End Conversation"), "Should contain end step");

        // Verify it includes the conversation name and description
        assertTrue(prompt.contains("Test Conversation"), "Should include conversation name");
        assertTrue(prompt.contains("Test Description"), "Should include conversation description");
    }

    @Test
    void generateConversationDescription_WithMultiplePredictionTypes_ShouldMentionAIAnalysis() {
        // Arrange
        String mockDescription = "Multiple AI analysis types for comprehensive predictions";
        when(llmService.getAnswerFromLLM(anyList(), anyString()))
                .thenReturn(mockDescription);

        // Act
        String description = generator.generateConversationDescription();

        // Assert
        assertNotNull(description);
        assertTrue(
                description.toLowerCase().contains("multi") ||
                        description.toLowerCase().contains("multiple") ||
                        description.toLowerCase().contains("analysis"),
                "Description should indicate multiple analysis types"
        );
    }

    @Test
    void generateConversationIcon_WithUserInputAndPrediction_ShouldReturnIcon() {
        // Arrange
        String mockIconUrl = "https://example.com/analytics-icon.png";
        when(llmService.generateImageFromLLM(anyString()))
                .thenReturn(mockIconUrl);

        // Act
        String icon = generator.generateConversationIcon();

        // Assert
        assertNotNull(icon);
        assertFalse(icon.isEmpty(), "Icon should not be empty");
        assertEquals(mockIconUrl, icon, "Icon URL should match the mocked value");
    }
}